// Standalone experiment only. Not linked into the launcher or exposed via JNI.
use std::env;
use std::fs;
use std::time::Instant;
use std::hint::black_box;

const LEVELS: [&[u8]; 8] = [b"INFO", b"Info", b"ERROR", b"Error", b"DEBUG", b"Debug", b"WARN", b"Warn"];

fn word(b: u8) -> bool { b.is_ascii_alphanumeric() || b == b'_' }

fn scan(text: &[u8], verify: bool) -> (u64, u64) {
    assert!(text.is_ascii(), "ASCII-only prototype; non-ASCII must use Kotlin");
    let mut i = 0usize;
    let mut count = 0u64;
    let mut checksum = 0u64;
    while i < text.len() {
        if text[i].is_ascii_alphabetic() && (i == 0 || !word(text[i - 1])) {
            let mut matched = false;
            for id in LEVELS {
                let end = i + id.len();
                if end <= text.len() && &text[i..end] == id && (end == text.len() || !word(text[end])) {
                    if verify { println!("{}:{}:{}", i, id.len(), std::str::from_utf8(id).unwrap()); }
                    count += 1;
                    checksum = checksum.wrapping_add((i as u64).wrapping_mul(31).wrapping_add(id.len() as u64));
                    i = end;
                    matched = true;
                    break;
                }
            }
            if matched { continue; }
        }
        i += 1;
    }
    (count, checksum)
}

fn main() {
    let args: Vec<String> = env::args().collect();
    if args.len() != 4 { eprintln!("usage: level_scanner <file> <verify|bench> <iterations>"); std::process::exit(2); }
    let text = fs::read(&args[1]).expect("read input");
    let iterations: usize = args[3].parse().expect("integer iterations");
    assert!(iterations > 0);
    assert!(text.is_ascii(), "ASCII-only prototype; non-ASCII must use Kotlin");
    match args[2].as_str() {
        "verify" => { scan(&text, true); }
        "bench" => {
            for _ in 0..10 { black_box(scan(black_box(&text), false)); }
            let start = Instant::now();
            let mut result = (0u64, 0u64);
            for _ in 0..iterations { result = black_box(scan(black_box(&text), false)); }
            println!("{} {} {}", start.elapsed().as_nanos(), result.0, result.1);
        }
        _ => panic!("unknown mode"),
    }
}

#[cfg(test)]
mod tests {
    use super::scan;
    #[test] fn standalone_boundaries() {
        assert_eq!(scan(b"INFO xWARN WARN_ WARN! Error/DEBUG Debug2", false).0, 4);
    }
    #[test] fn case_and_empty() {
        assert_eq!(scan(b"", false).0, 0);
        assert_eq!(scan(b"info ERROR Error debug WARN Warn", false).0, 4);
    }
    #[test] #[should_panic] fn rejects_non_ascii() { scan("INFO tiếng Việt".as_bytes(), false); }
}
