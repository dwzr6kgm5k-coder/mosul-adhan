#!/usr/bin/env python3
"""يبني docs/times.json من ملفات csv، سطر لكل يوم: التاريخ,الفجر,الشروق,الظهر,العصر,المغرب,العشاء (دقائق من منتصف الليل).

python3 tools/make_times.py a.csv [b.csv ...]   (إذا تكرر اليوم، الملف الأخير هو المعتمد)
"""
import datetime, json, pathlib, sys

times = {}
for path in sys.argv[1:]:
    for line in open(path, encoding="utf-8"):
        if not line.strip():
            continue
        day, *mins = line.strip().split(",")
        mins = [int(m) for m in mins]
        assert datetime.date.fromisoformat(day) and len(mins) == 6 and mins == sorted(mins) and 150 < mins[0] < mins[5] < 1439, line
        times[day] = mins
rows = ",\n".join(f'"{d}":{json.dumps(times[d], separators=(",", ":"))}' for d in sorted(times))
root = pathlib.Path(__file__).resolve().parent.parent
for out in ("docs/times.json", "app/src/main/res/raw/times.json"):
    (root / out).write_text("{\n" + rows + "\n}\n", encoding="utf-8")
print(len(times), "يوم", min(times), "إلى", max(times))
