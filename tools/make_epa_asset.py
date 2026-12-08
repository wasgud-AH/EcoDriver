"""Build app/src/main/assets/epa_vehicles.tsv from the filtered EPA vehicles CSV.

Usage: python tools/make_epa_asset.py path/to/vehicles_obd2_gas.csv
The input is EPA's vehicles.csv (fueleconomy.gov), already filtered to MY 1996+ gas/hybrid/plug-in hybrid.
"""
import csv
import sys
from pathlib import Path

COLS = ["year", "make", "model", "displ", "cylinders", "trany", "drive", "atvType", "comb08"]
OUT = Path(__file__).resolve().parent.parent / "app/src/main/assets/epa_vehicles.tsv"


def main(src: str) -> None:
    rows = set()
    with open(src, newline="", encoding="utf-8") as f:
        for r in csv.DictReader(f):
            if not r["comb08"] or int(r["comb08"]) <= 0:
                continue
            # tabs/newlines never appear in EPA text fields, but guard so the TSV can't break
            rows.add(tuple(r[c].replace("\t", " ").replace("\n", " ").strip() for c in COLS))
    ordered = sorted(rows, key=lambda r: (-int(r[0]), r[1].lower(), r[2].lower(), r[3:]))
    OUT.parent.mkdir(parents=True, exist_ok=True)
    with open(OUT, "w", encoding="utf-8", newline="\n") as f:
        f.write("\t".join(COLS) + "\n")
        for r in ordered:
            f.write("\t".join(r) + "\n")
    print(f"wrote {len(ordered)} rows to {OUT} ({OUT.stat().st_size // 1024} KB)")


if __name__ == "__main__":
    main(sys.argv[1])
