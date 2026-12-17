#!/usr/bin/env python3
"""Owner-only coupon generator for MyScanner premium.

The private key stays on the owner's machine. The Android app contains only
the matching public key and can verify a coupon, not create one.

Examples:
  python3 tools/coupon/generate_coupon.py --init
  python3 tools/coupon/generate_coupon.py
"""

from __future__ import annotations

import argparse
import base64
import os
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
REPO = ROOT.parent.parent
PRIVATE_KEY = ROOT / "owner-private.pem"
APP_PUBLIC_KEY = REPO / "app" / "src" / "main" / "res" / "raw" / "coupon_public.pem"
PAYLOAD = b"PREMIUM"
VERSION = 1
PREFIX = "MS1."


def openssl(args: list[str], data: bytes | None = None) -> bytes:
    result = subprocess.run(
        ["openssl", *args],
        input=data,
        capture_output=True,
        check=False,
    )
    if result.returncode != 0:
        message = result.stderr.decode("utf-8", "replace").strip() or "openssl gagal"
        raise SystemExit(message)
    return result.stdout


def public_pem_from_private() -> bytes:
    return openssl(["pkey", "-in", str(PRIVATE_KEY), "-pubout"])


def init_keys(force_new_key: bool) -> None:
    if PRIVATE_KEY.exists() and not force_new_key:
        print(f"Kunci privat sudah ada: {PRIVATE_KEY}")
    elif not PRIVATE_KEY.exists() and APP_PUBLIC_KEY.exists() and not force_new_key:
        raise SystemExit(
            "Kunci privat tidak ada, tetapi aplikasi sudah punya kunci publik. "
            "Salin tools/coupon/owner-private.pem dari komputer pemilik. "
            "Kunci baru hanya dibuat dengan --init --force-new-key, lalu APK harus dibangun ulang."
        )
    else:
        if PRIVATE_KEY.exists() and force_new_key:
            PRIVATE_KEY.unlink()
        openssl(
            [
                "genpkey",
                "-algorithm",
                "EC",
                "-pkeyopt",
                "ec_paramgen_curve:P-256",
                "-out",
                str(PRIVATE_KEY),
            ]
        )
        os.chmod(PRIVATE_KEY, 0o600)
        print(f"Kunci privat dibuat: {PRIVATE_KEY}")
        print("Jangan commit berkas ini dan jangan memasukkannya ke aplikasi.")

    APP_PUBLIC_KEY.parent.mkdir(parents=True, exist_ok=True)
    APP_PUBLIC_KEY.write_bytes(public_pem_from_private())
    print(f"Kunci publik ditulis: {APP_PUBLIC_KEY}")
    print("Jika kunci publik berubah, bangun ulang aplikasi sebelum membagikan APK.")


def require_matching_keys() -> None:
    if not PRIVATE_KEY.is_file():
        raise SystemExit(
            "Kunci privat belum ada. Jalankan: python3 tools/coupon/generate_coupon.py --init"
        )
    if not APP_PUBLIC_KEY.is_file():
        raise SystemExit(
            "Kunci publik aplikasi belum ada. Jalankan: python3 tools/coupon/generate_coupon.py --init"
        )
    expected = APP_PUBLIC_KEY.read_bytes().replace(b"\r\n", b"\n").strip()
    actual = public_pem_from_private().replace(b"\r\n", b"\n").strip()
    if expected != actual:
        raise SystemExit(
            "Kunci privat tidak cocok dengan kunci publik di aplikasi. "
            "Pakai kunci yang sama, atau jalankan --init --force-new-key lalu bangun ulang APK."
        )


def encode_coupon(signature: bytes) -> str:
    blob = bytes([VERSION, len(PAYLOAD)]) + PAYLOAD + signature
    token = base64.urlsafe_b64encode(blob).decode("ascii").rstrip("=")
    return PREFIX + token


def generate_coupon() -> str:
    require_matching_keys()
    signature = openssl(["dgst", "-sha256", "-sign", str(PRIVATE_KEY)], PAYLOAD)
    return encode_coupon(signature)


def main() -> None:
    parser = argparse.ArgumentParser(description="Buat kode kupon premium MyScanner.")
    parser.add_argument(
        "--init",
        action="store_true",
        help="Buat kunci privat jika belum ada, lalu tulis kunci publik ke aplikasi.",
    )
    parser.add_argument(
        "--force-new-key",
        action="store_true",
        help="Ganti kunci privat. Kupon lama tidak berlaku setelah APK baru dibagikan.",
    )
    args = parser.parse_args()

    if args.force_new_key and not args.init:
        raise SystemExit("--force-new-key hanya dipakai bersama --init.")

    if args.init:
        init_keys(force_new_key=args.force_new_key)
        if not sys.stdout.isatty():
            return
        print()

    print(generate_coupon())


if __name__ == "__main__":
    main()
