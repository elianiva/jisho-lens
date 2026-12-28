# jisho-dict

`jisho-dict` imports Yomitan dictionary archives into one SQLite file. It accepts every bank a Yomitan dictionary can hold: terms, kanji, term metadata (frequency and pitch), kanji metadata, tags, media, and `styles.css`.

Build it with `BLOOD_CC=clang blood build jisho.cli.main -o jisho-dict`.

`lookup` splits long text into words with a tokenizer model. `core/tools/pack_ipadic.py` writes that model to `ipadic.bin`. The tool reads `ipadic.bin` from the current directory, or the path that `--model` gives.

```sh
jisho-dict import JMdict_english.zip --db jisho_lens.db
jisho-dict list --db jisho_lens.db
jisho-dict lookup 食べる --db jisho_lens.db
jisho-dict lookup 食べさせられた --db jisho_lens.db
jisho-dict search eat --db jisho_lens.db
jisho-dict kanji 食 --db jisho_lens.db
jisho-dict remove JMdict --db jisho_lens.db
```

`import` accepts several archives at once and an `--alias` name. `--json` prints machine-readable output and `--vacuum` compacts the file after importing. Importing a dictionary whose title already exists replaces it and keeps its priority, alias, and enabled state.
