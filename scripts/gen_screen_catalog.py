from pathlib import Path
import re

p_main = Path("app/src/main/java/com/yamraj/real/MainActivity.kt")
m = p_main.read_text(encoding="utf-8")

route_block = re.search(r'sealed class AppRoute\s*\{(.*?)\n\}', m, re.DOTALL)
if not route_block:
    raise SystemExit("MISS: AppRoute block nahi mila")

obj_names = re.findall(r'data object\s+(\w+)\s*:\s*AppRoute\(\)', route_block.group(1))
if not obj_names:
    raise SystemExit("MISS: AppRoute data objects nahi mile")

def to_snake(name: str) -> str:
    return re.sub(r'(?<!^)(?=[A-Z])', '_', name).lower()

def to_label(name: str) -> str:
    return re.sub(r'(?<!^)(?=[A-Z])', ' ', name)

entries_kt = ",\n        ".join(
    f'"{to_snake(n)}" to "{to_label(n)}"' for n in obj_names
)

cat_path = Path("app/src/main/java/com/yamraj/real/core/design/GeneratedScreenCatalog.kt")
cat_code = f'''package com.yamraj.real.core.design

/**
 * Auto-generated from AppRoute in MainActivity.kt + DockTabId.entries.
 * Works for both normal (static) and live/animated wallpapers.
 */
object GeneratedScreenCatalog {{
    val wallpaperTargets: List<Pair<String, String>>
        get() = listOf("all" to "All") +
            DockTabId.entries.map {{
                it.name.lowercase() to it.name.lowercase().replaceFirstChar {{ ch -> ch.uppercase() }}
            }} +
            listOf(
        {entries_kt}
            )
}}
'''

if cat_path.exists() and cat_path.read_text(encoding="utf-8") == cat_code:
    print(f"SKIP: GeneratedScreenCatalog.kt already up to date ({len(obj_names)} sub-screens)")
else:
    cat_path.write_text(cat_code, encoding="utf-8")
    print(f"OK: Generated {cat_path} with {len(obj_names)} sub-screen(s)")
