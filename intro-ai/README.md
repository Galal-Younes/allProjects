# XOR Cipher - Introduction to AI

A console program that encrypts and decrypts text with the XOR cipher. You give it a text and a
key, and it gives you back the cipher as hex. Give it that hex back with the same key, and you get
the original text again.

XOR is its own inverse, which is why one program handles both directions: `(x ^ k) ^ k = x`. The
key can be a number from 0 to 255, a single character, or a whole string. When the key is shorter
than the text, it repeats.

## How to run

```bash
python xor_cipher.py
```

Python 3 only, nothing to install. The program asks for the mode, the text, the key type and the
key, then prints the result twice: as hex and as raw characters.

## Example

Encrypting `hello` with the number key `42`:

```text
1: Encrypt
2: Decrypt (hex input)
> 1
Enter text: hello
1: Number
2: Char
3: Key string
> 1
Enter key: 42
Cipher (hex): 424f464645
Cipher (raw): BOFFE
```

Running it again with the same key, choosing decrypt and pasting `424f464645`, prints `hello` back.

A short key like this is easy to break, so the program shows the operation itself rather than a way
to protect a message.
