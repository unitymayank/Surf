# Audio Lab Parity Checklist

> Owns: `app/src/main/java/com/surf/music/ui/screens/AudioLabScreen.kt`
> References: Auris, ReChord, SimpMusic, Echo-Music

| Feature | Status | Notes |
| --- | --- | --- |
| **Honest Lossless / NerdStats Card** | Done | Circular `0–100` `AudioFidelityScore` gauge (`Canvas`), tier badge (`FidelityBadge`), codec, bitrate, sample rate, bit depth, channels, active route name/icon |
| **Per-Metric Breakdown** | Done | Collapsible breakdown bars: Codec (30), Sample Rate (20), Bit Depth (15), Bitrate (20), Channels (5), USB DAC bonus (10), `dynamicRangeNote` |
| **5-Stage Audio Pipeline Dialog** | Done | `Decoder -> DSP/EQ -> Resampler -> Mixer -> Output` live modal dialog (`AudioPipelineInspectorDialog`); also accepts external `onOpenPipeline` hook |
| **10-Band Parametric EQ** | Done | Smooth cubic Bézier frequency-response `Canvas` with gradient fill, dashed dB gridlines, 10 sliders (−12 to +12 dB), tap frequency label to zero band, Reset button |
| **Preamp & Balance Sliders** | Done | `-12dB..+12dB` preamp and `L..C..R` balance sliders wired via optional `onPreampChange` / `onBalanceChange` callbacks |
| **16–22 EQ Presets** | Done | 19 total preset chips: 11 `EqPreset` enum entries + 8 curated extras (`Pop`, `Jazz`, `R&B`, `Lo-Fi`, `Metal`, `Podcast`, `Treble+`, `Deep Bass`) |
| **Bass Boost & 3D Spatial / Virtualizer** | Done | Sliders (`0–100%`) mirrored to `EqualizerState.bassBoostStrength` / `virtualizerStrength` + optional callbacks |
| **Night Compressor / Loudness Normalizer** | Done | Full-row accessible toggle wired directly to `AppSettings.normalizeAudio` |
| **Vocal Cut / Karaoke (Sing)** | Partial (UI) | Toggle, `Voice Gate` / `Band Limited` mode chips, attenuation slider; local `rememberSaveable` state pending native DSP hook |
| **Crossfeed (bs2b) & Reverb / Room** | Partial (UI) | Toggle + level slider and 6-preset selector (`Off`, `Small Room`, `Studio`, `Concert Hall`, `Club`, `Cathedral`); local `rememberSaveable` state pending native DSP hook |
| **USB DAC & Bit-Perfect Panel** | Done | Connected state, VID/PID, negotiated rate/depth, supported sample-rate chips, EXCLUSIVE/REQUESTED/SHARED badge, route-aware warning banner when BT/speaker active |
| **Connected Output Devices List** | Done | Renders `connectedDevices` with active checkmark, rate/depth/channels, and Bit-Perfect tag (falls back to USB DAC / Phone Speaker) |
| **Gapless, Skip Silence, Crossfade & ReplayGain** | Done | Accessible toggles wired to `AppSettings`; equal-power crossfade slider (`0–12s`) with live dual-curve `Canvas` preview; ReplayGain preamp slider (`-12..+12 dB`) |
| **Playback Speed Quick Selector** | Done | Chips (`0.75×`, `1×`, `1.15×`, `1.25×`, `1.5×`, `2×`) with optional `onPlaybackSpeedChange` callback |
| **Accessibility** | Done | All toggle rows use full-row `.toggleable(role = Role.Switch)` with `Switch(onCheckedChange = null)` and `>= 48dp` targets; tabular numerals (`tnum`) throughout |
