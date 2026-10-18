# Release evaluation

This directory intentionally contains no fabricated video URLs or invented annotations. A completed
60-video annotated corpus and paid-provider run are prerequisites to enabling the feature.

Select 20 public single-video URLs from each platform, covering English/French and all scenarios in
`docs/video-recipe-import.md`. Freeze the selection before measurement. For each case, a human watches
or reads the source and records the recipe(s), every explicitly stated numerical fact, missing fields,
source excerpts, and timestamps. Keep these annotations separate from the extracted output until scoring.

Run each URL through the server's create/poll API. Record retrieval failures even if pasted text can
recover a recipe; fallback must not improve platform retrieval scores. Compare extracted numeric facts
against the human annotation. Count every numeric fact in ingredients, servings, cooking times,
temperatures and step instructions. Preserve the extraction output and source annotation for audit.

Write one JSON object per case to `results.jsonl`:

```
{"id":"unique-case-id","platform":"youtube","language":"en","url":"https://...","scenario":"no_captions","retrieval_success":true,"annotated":true,"numeric_predicted":4,"numeric_correct":4,"missing_information_case":true,"invented_numeric":0,"latency_ms":42000,"cost_micros":18000,"annotation_file":"annotations/case.json","output_file":"outputs/case.json"}
```

`annotation_file` must contain nonempty `facts`, `missing_fields`, `evidence` lists (the latter two may
be empty) and a `reviewer`; `output_file` contains the actual job JSON. Paths are relative to the results
file. A failed retrieval may reference an output containing its error; it still requires an annotation.
The scorer refuses incomplete, duplicate or unannotated datasets. Numeric precision is independent of
retrieval success; incorrect quantities count as false positives. `invented_numeric` specifically counts
unsupported numeric facts in missing-information cases. Retain the operator's model/provider version
record alongside the dataset. This script is offline and never contacts providers or uploads annotations.

```
python3 scripts/video-import-eval/score.py /absolute/path/to/results.jsonl
```
