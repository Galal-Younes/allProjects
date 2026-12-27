def xor_bytes(data: bytes, key: bytes) -> bytes:
    return bytes(b ^ key[i % len(key)] for i, b in enumerate(data))

def show(result: bytes):
    print("Cipher (hex):", result.hex())
    print("Cipher (raw):", result.decode("latin-1"))

print("=" * 24)
print(" Welcome To Mr-Geek Xor")
print("=" * 24)

mode = input("1: Encrypt\n2: Decrypt (hex input)\n> ").strip()
text = input("Enter text: ")
ktype = input("1: Number\n2: Char\n3: Key string\n> ").strip()

key_in = input("Enter key: ")
if not key_in:
    raise SystemExit("Key can't be empty")

if ktype == "1":
    try:
        key = bytes([int(key_in) & 0xFF])
    except ValueError:
        raise SystemExit("Key must be a number")
elif ktype == "2":
    key = key_in[0].encode()
else:
    key = key_in.encode()

if mode == "1":
    show(xor_bytes(text.encode(), key))
else:
    try:
        raw = bytes.fromhex(text)
    except ValueError:
        raise SystemExit("Invalid hex")
    print("Plain text:", xor_bytes(raw, key).decode(errors="replace"))