//! Standalone pure-Rust `surf` CLI exercising every `surf-core` engine module.

use std::env;
use std::fs;
use std::io::{self, Read};
use std::process::ExitCode;

use surf_core::backup::{serialize_backup_json, validate_and_sanitize_backup};
use surf_core::dsp::{
    apply_mid_side_vocal_cut, compute_12band_eq, equal_power_crossfade, find_eq_preset,
    replay_gain_linear, Bs2bCrossfeedState, NightCompressorState, EQ_BAND_FREQUENCIES_12_HZ,
    EQ_PRESETS,
};
use surf_core::fidelity::{score_audio_fidelity, AudioCodec, AudioFormatInput};
use surf_core::innertube::{
    build_player_request, parse_home_sections, parse_next_queue, parse_search_response,
    parse_search_suggestions, select_best_streams, InnerTubeClientType,
};
use surf_core::library::{
    compute_listening_stats, export_m3u, parse_m3u, parse_spotify_csv, Library, LibraryTrack,
};
use surf_core::lyrics::{parse_lyrics, LyricsFormat};
use surf_core::search::{rank_candidates, SearchCandidate};
use surf_core::sponsorblock::{
    effective_duration_ms, merge_segments, resolve_skip, total_skipped_ms, SponsorCategory,
    SponsorSegment,
};

fn read_input(path_arg: Option<&str>) -> Result<String, String> {
    match path_arg {
        Some(p) if p != "-" => fs::read_to_string(p).map_err(|e| format!("failed to read '{p}': {e}")),
        _ => {
            let mut buf = String::new();
            io::stdin()
                .read_to_string(&mut buf)
                .map_err(|e| format!("failed to read stdin: {e}"))?;
            Ok(buf)
        }
    }
}

fn print_usage() {
    println!(
        "surf — pure-Rust Surf core engine CLI\n\
         \n\
         USAGE:\n\
         \tsurf <subcommand> [args]\n\
         \n\
         SUBCOMMANDS:\n\
         \tfidelity <codec> <bitrate_kbps> <sample_rate_hz> <bit_depth> <channels> [--dac]\n\
         \tlyrics [file|-] [--at <ms>]\n\
         \teq <preset-name> [sample_rate_hz]\n\
         \tpresets\n\
         \tsponsorblock <pos_ms> <start:end[,start:end,...]>\n\
         \tsearch <query>\n\
         \tm3u [file|-]\n\
         \tspotify-csv [file|-]\n\
         \tstats\n\
         \tinnertube-parse <mode:player|search|home|next|suggestions> [file|-]\n\
         \tbackup-check [file|-]\n\
         \tdemo"
    );
}

fn cmd_fidelity(args: &[String]) -> Result<(), String> {
    if args.len() < 5 {
        return Err(
            "usage: surf fidelity <codec> <bitrate_kbps> <sample_rate_hz> <bit_depth> <channels> [--dac]"
                .to_string(),
        );
    }
    let codec = AudioCodec::from_str_lossy(&args[0]);
    let bitrate_kbps = args[1].parse::<u32>().map_err(|_| "invalid bitrate_kbps")?;
    let sample_rate_hz = args[2]
        .parse::<u32>()
        .map_err(|_| "invalid sample_rate_hz")?;
    let bit_depth = args[3].parse::<u8>().map_err(|_| "invalid bit_depth")?;
    let channels = args[4].parse::<u8>().map_err(|_| "invalid channels")?;
    let dac = args.iter().any(|a| a == "--dac");

    let report = score_audio_fidelity(&AudioFormatInput {
        codec,
        bitrate_kbps,
        sample_rate_hz,
        bit_depth,
        channels,
        usb_dac_bit_perfect: dac,
        direct_output: dac,
    });
    println!("{}", report.summary);
    println!(
        "breakdown: codec={} bitrate={} sample_rate={} bit_depth={} channels={} dac_bonus={}",
        report.breakdown.codec_score,
        report.breakdown.bitrate_score,
        report.breakdown.sample_rate_score,
        report.breakdown.bit_depth_score,
        report.breakdown.channel_score,
        report.breakdown.dac_bonus
    );
    Ok(())
}

fn cmd_lyrics(args: &[String]) -> Result<(), String> {
    let mut file: Option<&str> = None;
    let mut at_ms: Option<u64> = None;
    let mut i = 0;
    while i < args.len() {
        if args[i] == "--at" {
            let val = args.get(i + 1).ok_or("--at requires milliseconds")?;
            at_ms = Some(val.parse::<u64>().map_err(|_| "invalid --at ms")?);
            i += 2;
        } else {
            file = Some(args[i].as_str());
            i += 1;
        }
    }
    let raw = read_input(file)?;
    let parsed = parse_lyrics(&raw);
    let fmt = match parsed.format {
        LyricsFormat::Ttml => "TTML",
        LyricsFormat::EnhancedLrc => "EnhancedLRC",
        LyricsFormat::Lrc => "LRC",
        LyricsFormat::Plain => "Plain",
        LyricsFormat::Unknown => "Unknown",
    };
    println!(
        "format={fmt} lines={} synced={} word_synced={}",
        parsed.lines.len(),
        parsed.is_synced,
        parsed.is_word_synced
    );
    if let Some(pos) = at_ms {
        let state = parsed.lookup(pos);
        if let Some(li) = state.line_index {
            let line = &parsed.lines[li];
            println!(
                "active@{pos}ms: line[{li}] ({:.0}%) \"{}\"",
                state.line_progress * 100.0,
                line.text
            );
            if let Some(wi) = state.word_index {
                println!(
                    "  word[{wi}] ({:.0}%) \"{}\"",
                    state.word_progress * 100.0,
                    line.words[wi].text.trim()
                );
            }
        } else {
            println!("active@{pos}ms: none");
        }
    }
    Ok(())
}

fn cmd_presets() {
    println!("{} EQ presets (12-band):", EQ_PRESETS.len());
    for p in &EQ_PRESETS {
        println!(
            "  {:<18} [{:<9}] preamp={:+.1} dB",
            p.name, p.category, p.preamp_db
        );
    }
}

fn cmd_eq(args: &[String]) -> Result<(), String> {
    let name = args
        .first()
        .ok_or("usage: surf eq <preset-name> [sample_rate_hz]")?;
    let sr = args
        .get(1)
        .map(|s| s.parse::<f64>().map_err(|_| "invalid sample_rate_hz"))
        .transpose()?
        .unwrap_or(48_000.0);
    let preset =
        find_eq_preset(name).ok_or_else(|| format!("unknown preset '{name}' (run `surf presets`)"))?;
    let coeffs = compute_12band_eq(sr, &preset.gains_db_12, 1.41);
    println!(
        "preset={} category={} preamp={:+.1}dB sample_rate={sr:.0}Hz",
        preset.name, preset.category, preset.preamp_db
    );
    for (i, c) in coeffs.iter().enumerate() {
        println!(
            "  {:>7.1} Hz ({:+4.1} dB): b0={:+.5} b1={:+.5} b2={:+.5} a1={:+.5} a2={:+.5}",
            EQ_BAND_FREQUENCIES_12_HZ[i], preset.gains_db_12[i], c.b0, c.b1, c.b2, c.a1, c.a2
        );
    }
    Ok(())
}

fn cmd_sponsorblock(args: &[String]) -> Result<(), String> {
    if args.len() < 2 {
        return Err("usage: surf sponsorblock <pos_ms> <start:end[,start:end,...]>".to_string());
    }
    let pos_ms = args[0].parse::<u64>().map_err(|_| "invalid pos_ms")?;
    let mut raw_segs = Vec::new();
    for pair in args[1].split(',') {
        let (s, e) = pair
            .split_once(':')
            .ok_or_else(|| format!("invalid segment '{pair}', expected start:end"))?;
        let start_ms = s.trim().parse::<u64>().map_err(|_| "invalid segment start")?;
        let end_ms = e.trim().parse::<u64>().map_err(|_| "invalid segment end")?;
        raw_segs.push(SponsorSegment {
            start_ms,
            end_ms,
            category: SponsorCategory::Sponsor,
            uuid: format!("{start_ms}-{end_ms}"),
        });
    }
    let merged = merge_segments(&raw_segs);
    println!(
        "merged={} total_skipped_ms={} effective_of_180s={}ms",
        merged.len(),
        total_skipped_ms(&merged),
        effective_duration_ms(180_000, &merged)
    );
    for seg in &merged {
        println!("  [{}..{}]", seg.start_ms, seg.end_ms);
    }
    match resolve_skip(&merged, pos_ms, None, 100) {
        Some(d) => println!("skip@{pos_ms}ms -> {}ms", d.target_ms),
        None => println!("skip@{pos_ms}ms -> none"),
    }
    Ok(())
}

fn cmd_search(args: &[String]) -> Result<(), String> {
    let query = args.join(" ");
    let now = 1_750_000_000_000u64;
    let catalog = sample_catalog();
    let candidates: Vec<SearchCandidate> = catalog
        .iter()
        .map(|t| SearchCandidate {
            id: t.id.clone(),
            title: t.title.clone(),
            artist: t.artist.clone(),
            album: t.album.clone(),
            play_count: t.play_count,
            last_played_ms: t.last_played_ms,
        })
        .collect();
    let ranked = rank_candidates(&query, &candidates, now);
    println!("results for '{}': {}", query, ranked.len());
    for r in ranked {
        let track = catalog.iter().find(|t| t.id == r.id);
        let label = track
            .map(|t| format!("{} — {}", t.title, t.artist))
            .unwrap_or_else(|| r.id.clone());
        println!(
            "  [{:.3}] {} (text={:.3}, boost={:.3})",
            r.score, label, r.text_score, r.boost_score
        );
    }
    Ok(())
}

fn cmd_m3u(args: &[String]) -> Result<(), String> {
    let raw = read_input(args.first().map(String::as_str))?;
    let tracks = parse_m3u(&raw);
    println!("parsed {} M3U tracks:", tracks.len());
    for t in &tracks {
        println!("  {} — {} [{}] ({}s)", t.artist, t.title, t.codec, t.duration_ms / 1000);
    }
    Ok(())
}

fn cmd_spotify_csv(args: &[String]) -> Result<(), String> {
    let raw = read_input(args.first().map(String::as_str))?;
    let rows = parse_spotify_csv(&raw).map_err(|e| e.to_string())?;
    println!("parsed {} Spotify CSV rows:", rows.len());
    for r in &rows {
        println!("  {} — {} ({})", r.artist, r.title, r.album);
    }
    Ok(())
}

fn cmd_stats() {
    let lib = sample_library();
    let stats = lib.listening_stats();
    println!(
        "plays={} minutes={} avg_fidelity={}/100",
        stats.total_plays, stats.total_minutes, stats.avg_fidelity_score
    );
    println!("top artists:");
    for a in &stats.top_artists {
        println!("  {} — {} plays ({} min)", a.artist, a.play_count, a.total_ms / 60_000);
    }
    println!("tiers:");
    for t in &stats.tier_breakdown {
        println!("  {}: {}", t.badge, t.plays);
    }
}

fn cmd_innertube_parse(args: &[String]) -> Result<(), String> {
    let mode = args
        .first()
        .ok_or("usage: surf innertube-parse <player|search|home|next|suggestions> [file|-]")?;
    let raw = read_input(args.get(1).map(String::as_str))?;
    match mode.as_str() {
        "player" => {
            let sel = select_best_streams(&raw, true, Some(2160)).map_err(|e| e.to_string())?;
            println!("formats={}", sel.all_formats.len());
            if let Some(a) = sel.best_audio {
                println!(
                    "best_audio: itag={} codec={} bitrate={}bps loudness={:?}",
                    a.itag, a.codec, a.average_bitrate_bps, a.loudness_db
                );
            }
            if let Some(v) = sel.best_video {
                println!(
                    "best_video: itag={} codec={} {}x{}@{}fps",
                    v.itag,
                    v.codec,
                    v.width.unwrap_or(0),
                    v.height.unwrap_or(0),
                    v.fps.unwrap_or(0)
                );
            }
        }
        "search" => {
            let items = parse_search_response(&raw).map_err(|e| e.to_string())?;
            println!("search items={}", items.len());
            for i in items {
                println!("  [{:?}] {} — {} ({})", i.kind, i.title, i.artist, i.id);
            }
        }
        "home" => {
            let sections = parse_home_sections(&raw).map_err(|e| e.to_string())?;
            println!("home sections={}", sections.len());
            for s in sections {
                println!("  {} ({} items)", s.title, s.items.len());
            }
        }
        "next" => {
            let q = parse_next_queue(&raw).map_err(|e| e.to_string())?;
            println!("next queue items={}", q.len());
        }
        "suggestions" => {
            let sug = parse_search_suggestions(&raw).map_err(|e| e.to_string())?;
            for s in sug {
                println!("  {s}");
            }
        }
        _ => return Err(format!("unknown innertube-parse mode '{mode}'")),
    }
    Ok(())
}

fn cmd_backup_check(args: &[String]) -> Result<(), String> {
    let raw = read_input(args.first().map(String::as_str))?;
    let sanitized = validate_and_sanitize_backup(&raw).map_err(|e| e.to_string())?;
    println!(
        "valid backup: theme={} skin={} lyrics={} cache={}MB warnings={}",
        sanitized.theme_mode,
        sanitized.skin_type,
        sanitized.lyrics_style,
        sanitized.cache_size_mb,
        sanitized.warnings.len()
    );
    for w in &sanitized.warnings {
        println!("  warning: {w}");
    }
    println!("{}", serialize_backup_json(&sanitized));
    Ok(())
}

fn sample_catalog() -> Vec<LibraryTrack> {
    let now = 1_750_000_000_000u64;
    vec![
        LibraryTrack {
            id: "t1".to_string(),
            title: "Ocean Eyes".to_string(),
            artist: "Billie Eilish".to_string(),
            album: "Don't Smile at Me".to_string(),
            duration_ms: 200_000,
            uri: "file:///music/ocean_eyes.flac".to_string(),
            codec: "FLAC".to_string(),
            bitrate_kbps: 3200,
            sample_rate_hz: 96_000,
            bit_depth: 24,
            channels: 2,
            liked: true,
            play_count: 42,
            last_played_ms: now - 3_600_000,
        },
        LibraryTrack {
            id: "t2".to_string(),
            title: "Veridis Quo".to_string(),
            artist: "Daft Punk".to_string(),
            album: "Discovery".to_string(),
            duration_ms: 345_000,
            uri: "file:///music/veridis_quo.flac".to_string(),
            codec: "FLAC".to_string(),
            bitrate_kbps: 5400,
            sample_rate_hz: 192_000,
            bit_depth: 24,
            channels: 2,
            liked: true,
            play_count: 19,
            last_played_ms: now - 86_400_000,
        },
        LibraryTrack {
            id: "t3".to_string(),
            title: "Sunset Drive".to_string(),
            artist: "Surf Collective".to_string(),
            album: "Midnight Glass".to_string(),
            duration_ms: 215_000,
            uri: "https://example.com/sunset.opus".to_string(),
            codec: "OPUS".to_string(),
            bitrate_kbps: 256,
            sample_rate_hz: 48_000,
            bit_depth: 16,
            channels: 2,
            liked: false,
            play_count: 7,
            last_played_ms: now - 86_400_000 * 5,
        },
    ]
}

fn sample_library() -> Library {
    let mut lib = Library::new();
    for t in sample_catalog() {
        lib.add_track(t);
    }
    lib.create_playlist("pl_hires", "Hi-Res Waves", "Bit-perfect showcase");
    let _ = lib.add_to_playlist("pl_hires", "t1");
    let _ = lib.add_to_playlist("pl_hires", "t2");
    let _ = lib.record_play("t1", 1000, 200_000);
    let _ = lib.record_play("t2", 2000, 345_000);
    let _ = lib.record_play("t1", 3000, 200_000);
    let _ = lib.record_play("t3", 4000, 215_000);
    lib
}

fn cmd_demo() {
    println!("=== Surf Pure-Rust Core Engine Demo ===");
    let f = score_audio_fidelity(&AudioFormatInput {
        codec: AudioCodec::Flac,
        bitrate_kbps: 5400,
        sample_rate_hz: 192_000,
        bit_depth: 24,
        channels: 2,
        usb_dac_bit_perfect: true,
        direct_output: true,
    });
    println!("1. Fidelity: {}", f.summary);

    let l = parse_lyrics("[00:01.00]<00:01.00>Ride <00:01.50>the <00:02.00>wave");
    let st = l.lookup(1_750);
    println!(
        "2. Lyrics: format={:?} word_synced={} active_word={:?}",
        l.format, l.is_word_synced, st.word_index
    );

    let (go, gi) = equal_power_crossfade(0.5);
    let rg = replay_gain_linear(4.0, 0.9, 0.0, true);
    let (kl, kr) = apply_mid_side_vocal_cut(0.8, 0.8, 1.0);
    let mut xf = Bs2bCrossfeedState::default();
    let (xl, xr) = xf.process_sample(0.6, 0.0, 700.0, 4.5, 48_000.0);
    let mut comp = NightCompressorState::default();
    let cy = comp.process_sample(0.95, -18.0, 4.0, 6.0, 2.0, 48_000.0);
    println!(
        "3. DSP: presets={} xfade=({go:.2},{gi:.2}) rg={rg:.3} karaoke=({kl:.2},{kr:.2}) bs2b=({xl:.3},{xr:.3}) comp={cy:.3}",
        EQ_PRESETS.len()
    );

    let req = build_player_request(InnerTubeClientType::WebRemix, "dQw4w9WgXcQ");
    println!("4. InnerTube request bytes={}", req.len());

    let lib = sample_library();
    let m3u = export_m3u("Hi-Res Waves", &sample_catalog());
    let stats = compute_listening_stats(&lib.history, &sample_catalog());
    println!(
        "5. Library/Stats: m3u_lines={} plays={} mins={} avg_fidelity={}/100",
        m3u.lines().count(),
        stats.total_plays,
        stats.total_minutes,
        stats.avg_fidelity_score
    );
}

fn main() -> ExitCode {
    let args: Vec<String> = env::args().skip(1).collect();
    if args.is_empty() {
        print_usage();
        return ExitCode::SUCCESS;
    }

    let result = match args[0].as_str() {
        "fidelity" => cmd_fidelity(&args[1..]),
        "lyrics" => cmd_lyrics(&args[1..]),
        "eq" => cmd_eq(&args[1..]),
        "presets" => {
            cmd_presets();
            Ok(())
        }
        "sponsorblock" => cmd_sponsorblock(&args[1..]),
        "search" => cmd_search(&args[1..]),
        "m3u" => cmd_m3u(&args[1..]),
        "spotify-csv" => cmd_spotify_csv(&args[1..]),
        "stats" => {
            cmd_stats();
            Ok(())
        }
        "innertube-parse" => cmd_innertube_parse(&args[1..]),
        "backup-check" => cmd_backup_check(&args[1..]),
        "demo" => {
            cmd_demo();
            Ok(())
        }
        "-h" | "--help" | "help" => {
            print_usage();
            Ok(())
        }
        other => Err(format!("unknown subcommand '{other}' (run `surf help`)")),
    };

    match result {
        Ok(()) => ExitCode::SUCCESS,
        Err(msg) => {
            eprintln!("error: {msg}");
            ExitCode::FAILURE
        }
    }
}
