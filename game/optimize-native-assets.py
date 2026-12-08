"""Remove unused raster exports; convert remaining atlases to pixel-exact WebP."""
from pathlib import Path
from PIL import Image
import hashlib, json
root=Path("app/build/generated/nativeAssets")
before=sum(p.stat().st_size for p in root.iterdir() if p.is_file())
for p in root.glob("ref-title-*.png"): p.unlink()
for p in root.glob("ref-tiles*.png"): p.unlink()
(root/"reference-title.json").unlink(missing_ok=True)
for p in sorted(root.glob("ref-*.png")):
    image=Image.open(p).convert("RGBA")
    out=p.with_suffix(".webp")
    image.save(out,"WEBP",lossless=True,quality=100,method=6,exact=True)
    restored=Image.open(out).convert("RGBA")
    if restored.size!=image.size or restored.tobytes()!=image.tobytes():
        raise RuntimeError("Lossless verification failed: "+p.name)
    p.unlink()
manifest={p.name:hashlib.sha256(p.read_bytes()).hexdigest() for p in sorted(root.iterdir()) if p.is_file() and p.name!="integrity.json"}
(root/"integrity.json").write_text(json.dumps(manifest,separators=(",",":")),encoding="utf8")
after=sum(p.stat().st_size for p in root.iterdir() if p.is_file())
report={"before_assets_bytes":before,"after_assets_bytes":after,"remaining_atlases_verified_lossless":True}
Path("dist/size-report.json").write_text(json.dumps(report,indent=2))
print("Asset optimization:",report)
