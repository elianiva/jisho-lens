# Third-party notices

Jisho Lens is released under the MIT License (`LICENSE`). This file lists the
third-party material that the repository includes.

## Deconjugation rules

The rules in `core/data/deconjugator.json`
come from Jiten:

- Jiten, <https://github.com/Sirush/Jiten>, file
  `Shared/resources/deconjugator.json`, commit
  `6825e4965fed2819d71c2aa44d706d4ec77d72b4`. Licensed under the Apache License,
  Version 2.0.
- Jiten credits JL, <https://github.com/rampaa/JL>, for the updated rules and
  deconjugator. JL is licensed under the Apache License, Version 2.0.
- JL credits Nazeka, <https://github.com/wareya/nazeka>, for the original
  deconjugation rules. Nazeka's `dict/deconjugator.json` states: "This file is
  public domain data."

The rule data differs from the upstream file in one rule: the "do for someone"
rule marks あげる as godan (`v5r`), but あげる is ichidan, so this port uses
`v1`. `core/tools/gen_deinflect.py` turns the data into
`core/text/deinflect_rules.blood`. The deinflector in `core/text/deinflect.blood`
is a port of Jiten's rule semantics, so the rule data and that port are both
distributed under the Apache License, Version 2.0. The rest of Jisho Lens
remains under the MIT License.

The Apache License, Version 2.0 text is in
`core/data/LICENSE-APACHE-2.0.txt`.

## Kuromoji and IPADIC

`core/token/tokenizer.blood` ports the tokenizer of Kuromoji, a Japanese
morphological analyzer. `core/tools/pack_ipadic.py` repacks Kuromoji's IPADIC
model into the one file that the port reads:

- Kuromoji, <https://github.com/atilika/kuromoji>, `com.atilika.kuromoji:kuromoji-core` and
  `com.atilika.kuromoji:kuromoji-ipadic` version 0.9.0. Copyright 2010-2015
  Atilika Inc. and contributors. Licensed under the Apache License, Version
  2.0; the full text is in
  `core/data/LICENSE-APACHE-2.0.txt`.
- The IPADIC model is `mecab-ipadic-2.7.0-20070801`, obtained from
  <https://atilika.com/releases/mecab-ipadic/mecab-ipadic-2.7.0-20070801.tar.gz>.
  Nara Institute of Science and Technology (NAIST) holds the copyright. Use,
  reproduction, and distribution of the data is permitted, provided that any
  copy includes the NAIST and ICOT notices below.

NAIST disclaimer and ICOT Free Software conditions, as distributed with IPADIC:

> Nara Institute of Science and Technology (NAIST), the copyright holders,
> disclaims all warranties with regard to this software, including all implied
> warranties of merchantability and fitness, in no event shall NAIST be liable
> for any special, indirect or consequential damages or any damages whatsoever
> resulting from loss of use, data or profits, whether in an action of
> contract, negligence or other tortuous action, arising out of or in connection
> with the use or performance of this software.
>
> A large portion of the dictionary entries originate from ICOT Free Software.
> The following conditions for ICOT Free Software applies to the current
> dictionary as well.
>
> Each User may also freely distribute the Program, whether in its original form
> or modified, to any third party or parties, PROVIDED that the provisions of
> Section 3 ("NO WARRANTY") will ALWAYS appear on, or be attached to, the
> Program, which is distributed substantially in the same form as set out herein
> and that such intended distribution, if actually made, will neither violate or
> otherwise contravene any of the laws and regulations of the countries having
> jurisdiction over the User or the intended distribution itself.
>
> NO WARRANTY
>
> The program was produced on an experimental basis in the course of the research
> and development conducted during the project and is provided to users as so
> produced on an experimental basis. Accordingly, the program is provided
> without any warranty whatsoever, whether express, implied, statutory or
> otherwise. The term "warranty" used herein includes, but is not limited to,
> any warranty of the quality, performance, merchantability and fitness for a
> particular purpose of the program and the nonexistence of any infringement or
> violation of any right of any third party.
>
> Each user of the program will agree and understand, and be deemed to have
> agreed and understood, that there is no warranty whatsoever for the program
> and, accordingly, the entire risk arising from or otherwise connected with the
> program is assumed by the user.
>
> Therefore, neither ICOT, the copyright holder, or any other organization that
> participated in or was otherwise related to the development of the program and
> their respective officials, directors, officers and other employees shall be
> held liable for any and all damages, including, without limitation, general,
> special, incidental and consequential damages, arising out of or otherwise in
> connection with the use or inability to use the program or any product,
> material or result produced or otherwise obtained by using the program,
> regardless of whether they have been advised of, or otherwise had knowledge
> of, the possibility of such damages at any time during the project or
> thereafter. Each user will be deemed to have agreed to the foregoing by his or
> her commencement of use of the program. The term "use" as used herein
> includes, but is not limited to, the use, modification, copying and
> distribution of the program and the production of secondary products from the
> program.
>
> In the case where the program, whether in its original form or modified, was
> distributed or delivered to or received by a user from any person,
> organization or entity other than ICOT, unless it makes or grants independently
> of ICOT any specific warranty to the user in writing, such person,
> organization or entity, will also be exempted from and not be held liable to
> the user for any such damages as noted above as far as the program is
> concerned.

## Scan test fixture

`core/testdata/term_bank_1.json` holds a small set of
term rows copied from Jitendex, <https://jitendex.org>, for the segmentation
tests. The rows keep Jitendex's expressions, readings, part-of-speech codes,
rules, scores, and sequence numbers; the glosses are shortened. Jitendex is
licensed under the Creative Commons Attribution-ShareAlike 4.0 International
License (CC BY-SA 4.0), <https://creativecommons.org/licenses/by-sa/4.0/>. The
fixture data remains under that license; the code that reads it stays MIT.

## Zen Maru Gothic

The app downloads Zen Maru Gothic Bold on first start from the Google Fonts repository (https://github.com/google/fonts/tree/main/ofl/zenmarugothic) and uses it for Japanese headwords. It does not ship in the APK. The desktop app reads it from `build/fonts`, where `apps/desktop/fonts.sh` downloads it. The website serves a subset of it from `website/public/fonts/zen-maru-gothic.woff2`.

Copyright 2021 The Zen Maru Gothic Project Authors (https://github.com/googlefonts/zen-marugothic).

It is licensed under the SIL Open Font License, Version 1.1, available at https://openfontlicense.org.

## Allo

The app bundles a Latin and symbols subset of Allo (optical size, weight, and roundness axes) in `apps/android/src/main/res/font/allo.ttf`. The website serves the same subset, with the roundness axis fixed, from `website/public/fonts/allo.woff2`. The desktop app bundles three static cuts of the same subset, made with the fontTools instancer at full roundness, in `apps/desktop/fonts/`.

Copyright 2026 Josh Puckett (https://joshpuckett.me). Copyright (c) 2016 The Inter Project Authors (https://github.com/rsms/inter).

It is licensed under the SIL Open Font License, Version 1.1, available at https://openfontlicense.org. The full text is in the upstream repository: https://github.com/joshpuckett/allo/blob/main/OFL.txt

## PP-OCRv5 mobile

`apps/android/src/main/assets/ocr/det.onnx`, `rec.onnx`, and `dict.txt` are the
PP-OCRv5 mobile text detection and recognition models and the recognizer's
character list from PaddleOCR, <https://github.com/PaddlePaddle/PaddleOCR>,
converted from the PaddlePaddle format to ONNX with `paddlex --paddle2onnx`.
`ocr/scripts/rec_argmax.py` replaces the recognizer's final Softmax with an
ArgMax, so it outputs the best class at each step. `ocr/scripts/pack_models.py`
removes the recognizer's output classes for characters Japanese text does not
use, with their rows of the last layer's weights and the matching lines of
`dict.txt`. It also adds resizing and normalizing steps in front of the
detector, and writes `line.onnx`, which cuts one line out of the page for the
recognizer. `ocr/scripts/fuse.py` multiplies the scales, offsets, and batch
norms around each convolution into its weights, which changes the outputs only
by float rounding. The other weights are unchanged. PaddleOCR is licensed under
the Apache License, Version 2.0.

## ONNX Runtime

The app runs the OCR models with ONNX Runtime,
<https://github.com/microsoft/onnxruntime>, Copyright (c) Microsoft
Corporation, licensed under the MIT License.

> Permission is hereby granted, free of charge, to any person obtaining a copy
> of this software and associated documentation files (the "Software"), to deal
> in the Software without restriction, including without limitation the rights
> to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
> copies of the Software, and to permit persons to whom the Software is
> furnished to do so, subject to the following conditions:
>
> The above copyright notice and this permission notice shall be included in all
> copies or substantial portions of the Software.
>
> THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
> IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
> FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
> AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
> LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
> OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
> SOFTWARE.

## Android and Kotlin libraries

The APK also includes these libraries, all under the Apache License,
Version 2.0:

- AndroidX, with Jetpack Compose and Material 3, <https://github.com/androidx/androidx>
- Kotlin and the JetBrains annotations, <https://github.com/JetBrains/kotlin>
- kotlinx.coroutines, kotlinx.serialization, and atomicfu, <https://github.com/Kotlin>
- Okio, <https://github.com/square/okio>
- Guava's `listenablefuture`, <https://github.com/google/guava>
- JSpecify, <https://github.com/jspecify/jspecify>

## Blood

The core contains Blood's standard library and its `bsqlite` and `zip` packages,
and the desktop app also contains its `ui` and `image` packages,
<https://github.com/anomalyco/blood>, licensed under the MIT License. The
permission text under ONNX Runtime applies to them too, with this notice:

> Copyright (c) 2026 Anomaly

Blood's library includes code and data from other projects, among them the
Unicode Character Database, Zstandard, libdeflate, and Żmij.
<https://github.com/anomalyco/blood/blob/v0.0.26/THIRD-PARTY-NOTICES.md> lists
them with their licenses.
