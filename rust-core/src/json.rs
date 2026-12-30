//! Minimal, zero-dependency, safe JSON parser and serializer.
//!
//! Includes a strict recursion depth guard to prevent stack overflows on deeply nested inputs.

use std::fmt;

const MAX_JSON_DEPTH: usize = 64;

/// A JSON value tree.
#[derive(Debug, Clone, PartialEq)]
pub enum JsonValue {
    Null,
    Bool(bool),
    Number(f64),
    String(String),
    Array(Vec<JsonValue>),
    Object(Vec<(String, JsonValue)>),
}

impl JsonValue {
    /// Returns the object field matching `key`, if `self` is an object.
    pub fn get(&self, key: &str) -> Option<&JsonValue> {
        match self {
            Self::Object(entries) => entries.iter().find(|(k, _)| k == key).map(|(_, v)| v),
            _ => None,
        }
    }

    pub fn as_str(&self) -> Option<&str> {
        match self {
            Self::String(s) => Some(s.as_str()),
            _ => None,
        }
    }

    pub fn as_f64(&self) -> Option<f64> {
        match self {
            Self::Number(n) => Some(*n),
            _ => None,
        }
    }

    pub fn as_i64(&self) -> Option<i64> {
        match self {
            Self::Number(n) if n.is_finite() => Some(*n as i64),
            Self::String(s) => s.trim().parse::<i64>().ok(),
            _ => None,
        }
    }

    pub fn as_u64(&self) -> Option<u64> {
        match self {
            Self::Number(n) if n.is_finite() && *n >= 0.0 => Some(*n as u64),
            Self::String(s) => s.trim().parse::<u64>().ok(),
            _ => None,
        }
    }

    pub fn as_bool(&self) -> Option<bool> {
        match self {
            Self::Bool(b) => Some(*b),
            _ => None,
        }
    }

    pub fn as_array(&self) -> Option<&[JsonValue]> {
        match self {
            Self::Array(arr) => Some(arr.as_slice()),
            _ => None,
        }
    }

    pub fn as_object(&self) -> Option<&[(String, JsonValue)]> {
        match self {
            Self::Object(entries) => Some(entries.as_slice()),
            _ => None,
        }
    }

    /// Walks a nested path of object keys.
    pub fn get_path(&self, path: &[&str]) -> Option<&JsonValue> {
        let mut cur = self;
        for &key in path {
            cur = cur.get(key)?;
        }
        Some(cur)
    }
}

/// Errors produced when parsing JSON text.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum JsonError {
    UnexpectedEof,
    UnexpectedChar(char, usize),
    InvalidEscape(usize),
    InvalidNumber(usize),
    InvalidLiteral(usize),
    MaxDepthExceeded,
    TrailingCharacters(usize),
}

impl fmt::Display for JsonError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            Self::UnexpectedEof => write!(f, "unexpected end of JSON input"),
            Self::UnexpectedChar(ch, pos) => write!(f, "unexpected char '{}' at byte {}", ch, pos),
            Self::InvalidEscape(pos) => write!(f, "invalid escape sequence at byte {}", pos),
            Self::InvalidNumber(pos) => write!(f, "invalid number at byte {}", pos),
            Self::InvalidLiteral(pos) => write!(f, "invalid literal at byte {}", pos),
            Self::MaxDepthExceeded => write!(f, "maximum JSON nesting depth ({MAX_JSON_DEPTH}) exceeded"),
            Self::TrailingCharacters(pos) => write!(f, "trailing characters at byte {}", pos),
        }
    }
}

impl std::error::Error for JsonError {}

/// Parses a JSON document string into a [`JsonValue`].
pub fn parse_json(input: &str) -> Result<JsonValue, JsonError> {
    let cleaned = input.strip_prefix('\u{feff}').unwrap_or(input);
    let mut parser = Parser {
        src: cleaned,
        bytes: cleaned.as_bytes(),
        pos: 0,
    };
    parser.skip_ws();
    let val = parser.parse_value(0)?;
    parser.skip_ws();
    if parser.pos < parser.bytes.len() {
        return Err(JsonError::TrailingCharacters(parser.pos));
    }
    Ok(val)
}

/// Escapes a string as a JSON string literal (including surrounding quotes).
pub fn escape_json_str(s: &str) -> String {
    let mut out = String::with_capacity(s.len() + 2);
    out.push('"');
    for ch in s.chars() {
        match ch {
            '"' => out.push_str("\\\""),
            '\\' => out.push_str("\\\\"),
            '\u{08}' => out.push_str("\\b"),
            '\u{0C}' => out.push_str("\\f"),
            '\n' => out.push_str("\\n"),
            '\r' => out.push_str("\\r"),
            '\t' => out.push_str("\\t"),
            c if (c as u32) < 0x20 => {
                out.push_str(&format!("\\u{:04x}", c as u32));
            }
            c => out.push(c),
        }
    }
    out.push('"');
    out
}

struct Parser<'a> {
    src: &'a str,
    bytes: &'a [u8],
    pos: usize,
}

impl<'a> Parser<'a> {
    fn skip_ws(&mut self) {
        while self.pos < self.bytes.len() {
            match self.bytes[self.pos] {
                b' ' | b'\t' | b'\n' | b'\r' => self.pos += 1,
                _ => break,
            }
        }
    }

    fn peek(&self) -> Option<u8> {
        self.bytes.get(self.pos).copied()
    }

    fn parse_value(&mut self, depth: usize) -> Result<JsonValue, JsonError> {
        if depth > MAX_JSON_DEPTH {
            return Err(JsonError::MaxDepthExceeded);
        }
        self.skip_ws();
        let b = self.peek().ok_or(JsonError::UnexpectedEof)?;
        match b {
            b'{' => self.parse_object(depth + 1),
            b'[' => self.parse_array(depth + 1),
            b'"' => self.parse_string().map(JsonValue::String),
            b't' => self.expect_literal(b"true", JsonValue::Bool(true)),
            b'f' => self.expect_literal(b"false", JsonValue::Bool(false)),
            b'n' => self.expect_literal(b"null", JsonValue::Null),
            b'-' | b'0'..=b'9' => self.parse_number().map(JsonValue::Number),
            _ => {
                let ch = self.src[self.pos..].chars().next().unwrap_or('?');
                Err(JsonError::UnexpectedChar(ch, self.pos))
            }
        }
    }

    fn expect_literal(&mut self, lit: &[u8], val: JsonValue) -> Result<JsonValue, JsonError> {
        if self.bytes[self.pos..].starts_with(lit) {
            self.pos += lit.len();
            Ok(val)
        } else {
            Err(JsonError::InvalidLiteral(self.pos))
        }
    }

    fn parse_object(&mut self, depth: usize) -> Result<JsonValue, JsonError> {
        self.pos += 1; // '{'
        self.skip_ws();
        let mut entries = Vec::new();
        if self.peek() == Some(b'}') {
            self.pos += 1;
            return Ok(JsonValue::Object(entries));
        }

        loop {
            self.skip_ws();
            if self.peek() != Some(b'"') {
                return Err(match self.peek() {
                    Some(_) => {
                        let ch = self.src[self.pos..].chars().next().unwrap_or('?');
                        JsonError::UnexpectedChar(ch, self.pos)
                    }
                    None => JsonError::UnexpectedEof,
                });
            }
            let key = self.parse_string()?;
            self.skip_ws();
            match self.peek() {
                Some(b':') => self.pos += 1,
                Some(_) => {
                    let ch = self.src[self.pos..].chars().next().unwrap_or('?');
                    return Err(JsonError::UnexpectedChar(ch, self.pos));
                }
                None => return Err(JsonError::UnexpectedEof),
            }
            let value = self.parse_value(depth)?;
            entries.push((key, value));

            self.skip_ws();
            match self.peek() {
                Some(b',') => self.pos += 1,
                Some(b'}') => {
                    self.pos += 1;
                    return Ok(JsonValue::Object(entries));
                }
                Some(_) => {
                    let ch = self.src[self.pos..].chars().next().unwrap_or('?');
                    return Err(JsonError::UnexpectedChar(ch, self.pos));
                }
                None => return Err(JsonError::UnexpectedEof),
            }
        }
    }

    fn parse_array(&mut self, depth: usize) -> Result<JsonValue, JsonError> {
        self.pos += 1; // '['
        self.skip_ws();
        let mut items = Vec::new();
        if self.peek() == Some(b']') {
            self.pos += 1;
            return Ok(JsonValue::Array(items));
        }

        loop {
            let val = self.parse_value(depth)?;
            items.push(val);
            self.skip_ws();
            match self.peek() {
                Some(b',') => self.pos += 1,
                Some(b']') => {
                    self.pos += 1;
                    return Ok(JsonValue::Array(items));
                }
                Some(_) => {
                    let ch = self.src[self.pos..].chars().next().unwrap_or('?');
                    return Err(JsonError::UnexpectedChar(ch, self.pos));
                }
                None => return Err(JsonError::UnexpectedEof),
            }
        }
    }

    fn parse_string(&mut self) -> Result<String, JsonError> {
        self.pos += 1; // opening '"'
        let mut out = String::new();
        while self.pos < self.bytes.len() {
            let b = self.bytes[self.pos];
            if b == b'"' {
                self.pos += 1;
                return Ok(out);
            }
            if b == b'\\' {
                self.pos += 1;
                let esc = self.peek().ok_or(JsonError::UnexpectedEof)?;
                self.pos += 1;
                match esc {
                    b'"' => out.push('"'),
                    b'\\' => out.push('\\'),
                    b'/' => out.push('/'),
                    b'b' => out.push('\u{08}'),
                    b'f' => out.push('\u{0C}'),
                    b'n' => out.push('\n'),
                    b'r' => out.push('\r'),
                    b't' => out.push('\t'),
                    b'u' => {
                        let code = self.parse_hex4()?;
                        if (0xD800..=0xDBFF).contains(&code) {
                            // High surrogate: expect \uXXXX low surrogate.
                            if !self.bytes[self.pos..].starts_with(b"\\u") {
                                return Err(JsonError::InvalidEscape(self.pos));
                            }
                            self.pos += 2;
                            let low = self.parse_hex4()?;
                            if !(0xDC00..=0xDFFF).contains(&low) {
                                return Err(JsonError::InvalidEscape(self.pos));
                            }
                            let combined = 0x10000
                                + (((code - 0xD800) as u32) << 10)
                                + ((low - 0xDC00) as u32);
                            let ch = char::from_u32(combined)
                                .ok_or(JsonError::InvalidEscape(self.pos))?;
                            out.push(ch);
                        } else {
                            let ch = char::from_u32(code as u32)
                                .ok_or(JsonError::InvalidEscape(self.pos))?;
                            out.push(ch);
                        }
                    }
                    _ => return Err(JsonError::InvalidEscape(self.pos - 1)),
                }
            } else {
                let ch = self.src[self.pos..]
                    .chars()
                    .next()
                    .ok_or(JsonError::UnexpectedEof)?;
                if (ch as u32) < 0x20 {
                    return Err(JsonError::UnexpectedChar(ch, self.pos));
                }
                out.push(ch);
                self.pos += ch.len_utf8();
            }
        }
        Err(JsonError::UnexpectedEof)
    }

    fn parse_hex4(&mut self) -> Result<u16, JsonError> {
        if self.pos + 4 > self.bytes.len() {
            return Err(JsonError::UnexpectedEof);
        }
        let slice = &self.src[self.pos..self.pos + 4];
        let val = u16::from_str_radix(slice, 16).map_err(|_| JsonError::InvalidEscape(self.pos))?;
        self.pos += 4;
        Ok(val)
    }

    fn parse_number(&mut self) -> Result<f64, JsonError> {
        let start = self.pos;
        if self.peek() == Some(b'-') {
            self.pos += 1;
        }
        let int_start = self.pos;
        while let Some(b'0'..=b'9') = self.peek() {
            self.pos += 1;
        }
        if self.pos == int_start {
            return Err(JsonError::InvalidNumber(start));
        }
        if self.peek() == Some(b'.') {
            self.pos += 1;
            let frac_start = self.pos;
            while let Some(b'0'..=b'9') = self.peek() {
                self.pos += 1;
            }
            if self.pos == frac_start {
                return Err(JsonError::InvalidNumber(start));
            }
        }
        if matches!(self.peek(), Some(b'e' | b'E')) {
            self.pos += 1;
            if matches!(self.peek(), Some(b'+' | b'-')) {
                self.pos += 1;
            }
            let exp_start = self.pos;
            while let Some(b'0'..=b'9') = self.peek() {
                self.pos += 1;
            }
            if self.pos == exp_start {
                return Err(JsonError::InvalidNumber(start));
            }
        }
        let num_str = &self.src[start..self.pos];
        let val = num_str
            .parse::<f64>()
            .map_err(|_| JsonError::InvalidNumber(start))?;
        Ok(val)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_nested_json_and_unicode_escapes() {
        let raw = r#"{"ok":true,"arr":[1,-2.5,null],"txt":"caf\u00e9 \uD83C\uDF0A"}"#;
        let val = parse_json(raw).unwrap();
        assert_eq!(val.get("ok").and_then(JsonValue::as_bool), Some(true));
        assert_eq!(val.get("txt").and_then(JsonValue::as_str), Some("café 🌊"));
        assert_eq!(
            val.get("arr")
                .and_then(JsonValue::as_array)
                .map(|a| a.len()),
            Some(3)
        );
    }

    #[test]
    fn guards_max_depth_and_malformed_input() {
        let deep = "[".repeat(80) + &"]".repeat(80);
        assert_eq!(parse_json(&deep), Err(JsonError::MaxDepthExceeded));
        assert!(parse_json("{\"a\":1} trailing").is_err());
        assert!(parse_json("").is_err());
    }
}
