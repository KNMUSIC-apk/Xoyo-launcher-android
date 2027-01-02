// XOYO Launcher, GPL-3.0-or-later. Experimental only; not used by the app.
use std::{fs::File, io::{self, BufReader, Read}, path::Path};

const M: u32 = 0x5bd1e995;

// Two passes are required because MurmurHash2 incorporates the filtered length up front.
fn fingerprint(path: &Path, skip: &[bool; 256], seed: u32) -> io::Result<u32> {
    let file = File::open(path)?;
    let mut reader = BufReader::new(&file);
    let mut buffer = [0u8; 8192];
    let mut count = 0u32;
    loop {
        let n = reader.read(&mut buffer)?;
        if n == 0 { break; }
        for b in &buffer[..n] {
            if !skip[*b as usize] {
                count = count.checked_add(1).ok_or_else(|| io::Error::new(io::ErrorKind::InvalidData, "filtered data exceeds 32-bit length"))?;
            }
        }
    }
    drop(reader);
    use std::io::{Seek, SeekFrom};
    let mut file = file;
    file.seek(SeekFrom::Start(0))?;
    let mut reader = BufReader::new(file);
    let mut h = seed ^ count;
    let mut tail = [0u8; 4];
    let mut used = 0usize;
    let mut observed = 0u32;
    loop {
        let n = reader.read(&mut buffer)?;
        if n == 0 { break; }
        for &byte in &buffer[..n] {
            if skip[byte as usize] { continue; }
            observed = observed.checked_add(1).ok_or_else(|| io::Error::new(io::ErrorKind::InvalidData, "filtered data exceeds 32-bit length"))?;
            tail[used] = byte; used += 1;
            if used == 4 {
                let mut k = u32::from_le_bytes(tail).wrapping_mul(M);
                k ^= k >> 24;
                k = k.wrapping_mul(M);
                h = h.wrapping_mul(M) ^ k;
                used = 0;
            }
        }
    }
    if observed != count { return Err(io::Error::new(io::ErrorKind::InvalidData, "file changed between passes")); }
    for (i, &byte) in tail[..used].iter().enumerate() { h ^= (byte as u32) << (8 * i); }
    if used > 0 { h = h.wrapping_mul(M); }
    h ^= h >> 13; h = h.wrapping_mul(M); h ^= h >> 15;
    Ok(h)
}

fn main() -> io::Result<()> {
    let args: Vec<String> = std::env::args().collect();
    if args.len() != 4 { return Err(io::Error::new(io::ErrorKind::InvalidInput, "usage: fingerprint FILE SEED SKIP_CSV_OR_DASH")); }
    let seed: u32 = args[2].parse().map_err(|_| io::Error::new(io::ErrorKind::InvalidInput, "invalid seed"))?;
    let mut skip = [false; 256];
    if args[3] != "-" {
        for item in args[3].split(',') {
            let byte: u8 = item.parse().map_err(|_| io::Error::new(io::ErrorKind::InvalidInput, "invalid skip byte"))?;
            skip[byte as usize] = true;
        }
    }
    println!("{}", fingerprint(Path::new(&args[1]), &skip, seed)?);
    Ok(())
}
