# Embedded PDF fonts

The generated PDF documents must render Latin Extended characters such as `ă` (U+0103) or `ű` (U+0171)
occurring in candidate, list and question texts. The standard PDF fonts used by jsPDF by default are
limited to the WinAnsi encoding and drop those characters, so a Unicode font is embedded instead.

The font is embedded at compile time rather than loaded at runtime. jsPDF silently falls back to a
standard font when a font is unavailable, which would reintroduce the defect without any error.

## Font

| Property  | Value                                                                                             |
| --------- | ------------------------------------------------------------------------------------------------- |
| Family    | Roboto                                                                                            |
| Copyright | Copyright 2011 Google Inc. All Rights Reserved.                                                   |
| Licence   | Apache License 2.0                                                                                |
| Source    | npm package [`roboto-fontface`](https://www.npmjs.com/package/roboto-fontface) version `0.10.0`   |
| Tarball   | `https://registry.npmjs.org/roboto-fontface/-/roboto-fontface-0.10.0.tgz`                         |
| Integrity | `sha512-OlwfYEgA2RdboZohpldlvJ1xngOins5d7ejqnIBWr9KaMxsnBqotpptRXTyfNRLnFpqzX6sTDt+X+a+6udnU8g==` |

Source files taken from `package/fonts/roboto/`, with their SHA-256 checksums:

| Source file                 | Generated file               | SHA-256 of source                                                  |
| --------------------------- | ---------------------------- | ------------------------------------------------------------------ |
| `Roboto-Regular.woff`       | `roboto-regular.font.ts`     | `9ae9d6545d7d7d823f8a94010db77c1a0ff71e371e8bb158df1cb98395162507` |
| `Roboto-Bold.woff`          | `roboto-bold.font.ts`        | `b1767a0c3e5dfb3a5009efee4445ff15d6362e9285461e17bded186f1e9456f0` |
| `Roboto-RegularItalic.woff` | `roboto-italic.font.ts`      | `e1b2181ca3a817d49d830fce920478488170e6921fce6126d71e2eb2e7031805` |
| `Roboto-BoldItalic.woff`    | `roboto-bold-italic.font.ts` | `bc9285e19eca8d21b97742361b5fd8f7ef01cec47cc96029e0cba44f9b20a495` |

All four styles are embedded because jsPDF resolves each style independently and falls back silently
when one is missing. The tables use the bold style for headers and the italic style for some cells.

## Covered Unicode ranges

Basic Latin, Latin-1 Supplement, Latin Extended-A, Latin Extended-B, the general punctuation used in
the documents (dashes, quotation marks, bullet, ellipsis, per mille, guillemets), the euro sign and
the trade mark sign:

```
U+0020-007E,U+00A0-00FF,U+0100-017F,U+0180-024F,U+2010-2027,U+2030,U+2039,U+203A,U+20AC,U+2122
```

Characters outside these ranges are not rendered. Extend the ranges above and regenerate if a new
language requires it.

## Regeneration

The fonts are subset to keep the application bundle small. Regeneration requires Python with
`fonttools` (generated with version `4.64.0`) and produces byte-identical output for a given
`fonttools` version.

1. Download and extract the tarball listed above, then verify the source checksums.
2. Convert each `.woff` to `.ttf` (the WOFF container holds the same tables):

    ```python
    from fontTools.ttLib import TTFont
    font = TTFont('Roboto-Regular.woff')
    font.flavor = None
    font.save('roboto-regular-full.ttf')
    ```

3. Subset each font:

    ```
    python -m fontTools.subset roboto-regular-full.ttf \
        --unicodes=U+0020-007E,U+00A0-00FF,U+0100-017F,U+0180-024F,U+2010-2027,U+2030,U+2039,U+203A,U+20AC,U+2122 \
        --layout-features=kern,liga,ccmp,mark,mkmk \
        --no-hinting \
        --drop-tables+=DSIG \
        --output-file=roboto-regular.ttf
    ```

4. Base64-encode each subset and update the corresponding `*.font.ts` constant, keeping the copyright
   header and the `eslint-disable max-len` directive.
