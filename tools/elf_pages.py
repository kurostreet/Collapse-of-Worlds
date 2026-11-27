"""Check page alignment in Android native libraries and APK entries."""

import argparse
import json
import struct
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED, ZIP_STORED


PAGE_SIZE = 16 * 1024
ARM64 = 183


def load_segments(data):
    """Return class, machine and offsets, addresses, alignment of PT_LOAD entries."""
    if len(data) < 52 or data[:4] != b"\x7fELF" or data[5] != 1:
        raise ValueError("Invalid little-endian ELF header")
    elf_class = data[4]
    if elf_class == 2:
        offset, = struct.unpack_from("<Q", data, 32)
        entry_size, count = struct.unpack_from("<HH", data, 54)
        entry = struct.Struct("<IIQQQQQQ")
        pick = (2, 3, 7)
    elif elf_class == 1:
        offset, = struct.unpack_from("<I", data, 28)
        entry_size, count = struct.unpack_from("<HH", data, 42)
        entry = struct.Struct("<IIIIIIII")
        pick = (1, 2, 7)
    else:
        raise ValueError("Unrecognized ELF class")
    machine, = struct.unpack_from("<H", data, 18)
    if entry_size != entry.size or offset + entry_size * count > len(data):
        raise ValueError("Invalid ELF program header table")
    segments = []
    for index in range(count):
        values = entry.unpack_from(data, offset + index * entry_size)
        if values[0] == 1:
            segments.append(tuple(values[index] for index in pick))
    if not segments:
        raise ValueError("ELF has no PT_LOAD segments")
    return elf_class, machine, segments


def compliant(segments):
    return all(
        alignment >= PAGE_SIZE and alignment & (alignment - 1) == 0
        and (offset - address) % alignment == 0
        for offset, address, alignment in segments
    )


def apk_data_offset(file, info):
    file.seek(info.header_offset)
    signature, = struct.unpack("<I", file.read(4))
    if signature != 0x04034B50:
        raise ValueError("Invalid APK local file header")
    file.seek(info.header_offset + 26)
    name_size, extra_size = struct.unpack("<HH", file.read(4))
    return info.header_offset + 30 + name_size + extra_size


def inspect_package(path, check_apk_offsets=False):
    records = []
    with ZipFile(path) as package, path.open("rb") as raw:
        for info in sorted(package.infolist(), key=lambda value: value.filename):
            name = info.filename
            if not name.endswith(".so"):
                continue
            parts = name.split("/")
            if len(parts) not in (3, 4) or parts[-3] != "lib":
                raise ValueError(f"Unexpected location for native library: {name}")
            elf_class, machine, segments = load_segments(package.read(info))
            abi = parts[-2]
            expected = {"arm64-v8a": (2, ARM64), "armeabi-v7a": (1, 40)}.get(abi)
            if (elf_class, machine) != expected:
                raise ValueError(f"ABI mismatch for {name}")
            offset_ok = True
            if check_apk_offsets:
                if info.compress_type == ZIP_STORED:
                    offset_ok = apk_data_offset(raw, info) % PAGE_SIZE == 0
                else:
                    offset_ok = info.compress_type == ZIP_DEFLATED
            records.append({
                "name": name,
                "abi": abi,
                "min_load_alignment": min(alignment for _, _, alignment in segments),
                "elf_16_kib": compliant(segments),
                "zip_alignment_valid": offset_ok,
                "compressed": info.compress_type == ZIP_DEFLATED,
            })
    if {record["abi"] for record in records} != {"arm64-v8a", "armeabi-v7a"}:
        raise ValueError("Expected both Android ABIs")
    return records


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("package", type=Path)
    parser.add_argument("--check-apk-offsets", action="store_true")
    args = parser.parse_args()
    records = inspect_package(args.package, args.check_apk_offsets)
    print(json.dumps(records, indent=2))
    if any(not record["zip_alignment_valid"] or (
           record["abi"] == "arm64-v8a" and not record["elf_16_kib"])
           for record in records):
        parser.exit(1, "Android ELF or ZIP alignment checks failed\n")


if __name__ == "__main__":
    main()
