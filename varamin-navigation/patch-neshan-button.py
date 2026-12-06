#!/usr/bin/env python3
"""Add a one-tap Neshan live-traffic shortcut without changing offline navigation."""
from pathlib import Path

target = Path("atlas/app/src/main/kotlin/com/danemadsen/atlas/ui/map/map-screen.kt")
if not target.is_file():
    raise SystemExit(f"Atlas map screen not found: {target}")

source = target.read_text(encoding="utf-8")

def once(old: str, new: str, label: str) -> None:
    global source
    if new in source:
        return
    if source.count(old) != 1:
        raise SystemExit(f"Could not safely locate {label}: expected one anchor, found {source.count(old)}")
    source = source.replace(old, new, 1)

once(
    "import android.content.Context\n",
    "import android.content.Context\nimport android.content.Intent\nimport android.net.Uri\n",
    "Android intent imports",
)
once(
    "fun MapScreen() {\n",
    "fun MapScreen() {\n    val app_context = LocalContext.current\n",
    "MapScreen context",
)
anchor = "        val active_tab by view_model.activeTab.collectAsStateWithLifecycle()\n"
addition = """        if (ready != null) {
            Button(
                onClick = {
                    val trafficUri = Uri.parse("https://neshan.org/maps/@35.35053,51.64097,13z,0.0p")
                    app_context.startActivity(Intent(Intent.ACTION_VIEW, trafficUri))
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp),
            ) {
                Text("ترافیک آنلاین")
            }
        }
"""
once(anchor, addition + anchor, "traffic shortcut insertion point")
target.write_text(source, encoding="utf-8")
print("Added Neshan live-traffic shortcut to the map screen")
