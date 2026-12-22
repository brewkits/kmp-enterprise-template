# Mini-app manifest signing (version 2)

A mini-app is launched only if its manifest carries a valid publisher signature
(`core/miniapp-runtime/.../security/MiniAppSignatureVerifier.kt`).

- Algorithm: RSA-PSS with SHA-256.
- The app holds the publisher's public key as base64 DER (Koin property `miniapp.publicKey`).
- `MiniAppManifest.signature` is the base64 signature over the payload below.

## Signed payload

UTF-8, every line ends with `\n` (including the last):

```
KMP-MINIAPP-MANIFEST-V2
<len>:<id>
<len>:<name>
<len>:<version>
<len>:<iconUrl, empty when absent>
<len>:<entryDeepLink>
<number of permissions>
<len>:<permission>          one line per permission, sorted
```

`<len>` is the UTF-8 **byte** length of the value. Length-prefixing means no value can be
mistaken for the next whatever characters it contains (version 1 joined fields with `:` and
permissions with `,`, and did not cover the icon).

Example (no icon, permissions `location`, `camera`):

```
KMP-MINIAPP-MANIFEST-V2
7:booking
12:Đặt chỗ
5:1.2.0
0:
25:kmpbase://miniapp/booking
2
6:camera
8:location
```

## Signing with OpenSSL

```sh
openssl dgst -sha256 -sigopt rsa_padding_mode:pss -sigopt rsa_pss_saltlen:32 \
  -sign publisher_private.pem payload.txt | base64
```

The salt length must match what the app verifies with (32 bytes, the SHA-256 digest size).
