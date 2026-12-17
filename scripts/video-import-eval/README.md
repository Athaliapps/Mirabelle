# Release evaluation

This directory intentionally contains no fabricated video URLs or invented annotations. Run the same
annotated corpus on a physical iPhone and Android phone before enabling production access.

Select 20 public single-video URLs from each platform, covering English and French.
Include `short`, `long`, `no_captions`, `sparse_description`, `conflicting_numbers`, `silent` and
`multiple_recipes` cases. Freeze the selection before measurement.
For each case, a human watches or reads the source and records the recipe(s), every explicitly stated numerical fact, missing fields,
source excerpts, and timestamps. Keep these annotations separate from the extracted output until scoring.

Share each video from its source app. Record whether the payload included a link, description,
or media. For a link, record which source supplied the text. Distinguish public descriptions,
published captions and local speech or frame recognition. Record any access error and whether
the device reached the editor. A simulated provider can verify the data flow, but cannot supply
quality scores. Count an automatic retrieval only when the initial share yields a recipe with ingredients
and preparation steps. A link that needs a file or pasted text is a retrieval failure. Score the
initial result and record any fallback separately. Compare extracted numeric facts
against the human annotation. Count every numeric fact in ingredients, servings, cooking times,
temperatures and step instructions. Preserve the extraction output and source annotation for audit.

Write one JSON object per case to `results.jsonl`:

```
{"id":"unique-case-id","platform":"youtube","language":"en","url":"https://...","scenario":"no_captions","retrieval_success":true,"annotated":true,"numeric_predicted":4,"numeric_correct":4,"missing_information_case":true,"invented_numeric":0,"fallback":"none","peak_memory_mb":340,"battery_drop_percent":0.5,"latency_ms":42000,"cost_micros":18000,"annotation_file":"annotations/case.json","output_file":"outputs/case.json"}
```

`annotation_file` must contain nonempty `facts`, `missing_fields`, `evidence` lists (the latter two may
be empty) and a `reviewer`; `output_file` contains the actual job JSON. Paths are relative to the results
file. A failed retrieval may reference an output containing its error; it still requires an annotation.
The scorer refuses incomplete, duplicate or unannotated datasets. Numeric precision is independent of
retrieval success; incorrect quantities count as false positives. `invented_numeric` specifically counts
unsupported numeric facts in missing-information cases. Retain the operator's model/provider version
record alongside the dataset. This script is offline and never contacts providers or uploads annotations.

```
python3 scripts/video-import-eval/score.py --device /absolute/path/to/results.jsonl
```

Keep a separate results file for each device. Record the OS, model, app build, test conditions
and profiler trace. Time the initial share to a reviewable draft or a request for more input.
Measure peak app memory in MB and battery level change in percentage points with the device
unplugged. Use Instruments or Android Studio Profiler alongside device battery readings. Use the
same screen brightness and network. Keep the raw readings, including zero changes below the
measurement resolution. Set `fallback` to `none`, `file` or `text`. Never count fallback
numbers in automatic precision. A missing measurement fails the device check.

Require at least 18 successful automatic imports for each group of 20, at least 95% numeric
precision overall, and zero invented quantities in missing-information cases on each phone.
The command without `--device` still scores archived results without hardware measurements.
