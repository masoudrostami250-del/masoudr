#!/usr/bin/env python3
"""Add the Neshan shortcut and a live full-route camera toggle to Atlas."""
from pathlib import Path

target = Path("atlas/app/src/main/kotlin/com/danemadsen/atlas/ui/map/map-screen.kt")
if not target.is_file():
    raise SystemExit(f"Atlas map screen not found: {target}")

source = target.read_text(encoding="utf-8")

def once(old: str, new: str, label: str) -> None:
    global source
    if new in source:
        return
    count = source.count(old)
    if count != 1:
        raise SystemExit(f"Could not safely locate {label}: expected one anchor, found {count}")
    source = source.replace(old, new, 1)

# Existing Neshan shortcut.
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
traffic_anchor = "        val active_tab by view_model.activeTab.collectAsStateWithLifecycle()\n"
traffic_button = """        if (ready != null) {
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
if "Text(\"ترافیک آنلاین\")" not in source:
    once(traffic_anchor, traffic_button + traffic_anchor, "traffic shortcut insertion point")

# A local camera mode toggle belongs to the active navigation screen only.
once(
    "    var search_focused by remember { mutableStateOf(false) }\n",
    "    var search_focused by remember { mutableStateOf(false) }\n"
    "    var show_full_route by remember { mutableStateOf(false) }\n",
    "full-route state",
)
once(
    "    LaunchedEffect(navigating) { if (!navigating) nav_stop_edit = null }\n",
    "    LaunchedEffect(navigating) {\n"
    "        if (!navigating) {\n"
    "            nav_stop_edit = null\n"
    "            show_full_route = false\n"
    "        }\n"
    "    }\n",
    "navigation state reset",
)
once(
    "                routeState = route_state,\n                navState = nav_state,\n",
    "                routeState = route_state,\n                navState = nav_state,\n"
    "                showFullRoute = show_full_route,\n",
    "AtlasMap full-route argument",
)
once(
    "                    TurnBanner(snapshot = (nav_state as NavigationCoordinator.NavState.Navigating).snapshot)\n",
    "                    TurnBanner(snapshot = (nav_state as NavigationCoordinator.NavState.Navigating).snapshot)\n"
    "                    Button(onClick = { show_full_route = !show_full_route }) {\n"
    "                        Text(if (show_full_route) \"بازگشت به مسیریابی\" else \"مشاهده کل مسیر\")\n"
    "                    }\n",
    "full-route button",
)

# Pass the mode into the MapLibre owner.
once(
    "    navState: NavigationCoordinator.NavState,\n",
    "    navState: NavigationCoordinator.NavState,\n"
    "    showFullRoute: Boolean = false,\n",
    "AtlasMap parameter",
)

# A full-route fit supersedes the first close-up camera move.
once(
    "    LaunchedEffect(loaded_style, navState) {\n",
    "    LaunchedEffect(loaded_style, navState, showFullRoute) {\n",
    "navigation camera effect key",
)
old_camera = """                if (snapshot?.snapped != null && !first_nav_camera_done.value) {
                    first_nav_camera_done.value = true
                    // cancelTransitions first: a queued preview fit-bounds
                    // (or a stale follow animator) must not fight this move.
                    map.cancelTransitions()
                    map.animateCamera(
                        CameraUpdateFactory.newCameraPosition(
                            CameraPosition.Builder()
                                .target(LatLng(snapshot.snapped.lat, snapshot.snapped.lon))
                                .zoom(NAV_ZOOM)
                                // No bearing from the chip yet (a stationary
                                // first fix): keep whatever heading the
                                // camera had rather than snapping to north.
                                .bearing(snapshot.bearing ?: map.cameraPosition.bearing)
                                .build(),
                        )
                    )
                }
"""
new_camera = """                if (showFullRoute && ns.result.points.isNotEmpty()) {
                    first_nav_camera_done.value = true
                    val bounds = LatLngBounds.Builder()
                    ns.result.points.forEach { bounds.include(LatLng(it.lat, it.lon)) }
                    map.cancelTransitions()
                    programmatic_camera = true
                    val fitted = map.getCameraForLatLngBounds(
                        bounds.build(),
                        intArrayOf(
                            ROUTE_BOUNDS_PADDING_PX,
                            routeTopPadding + ROUTE_BOUNDS_PADDING_PX,
                            ROUTE_BOUNDS_PADDING_PX,
                            routeBottomPadding + ROUTE_BOUNDS_PADDING_PX,
                        ),
                    )
                    if (fitted == null) {
                        map.animateCamera(
                            CameraUpdateFactory.newLatLngBounds(bounds.build(), ROUTE_BOUNDS_PADDING_PX)
                        )
                    } else {
                        val capped = if (fitted.zoom > primary.maxZoom + PREVIEW_MAX_OVERZOOM) {
                            CameraPosition.Builder(fitted)
                                .zoom(primary.maxZoom + PREVIEW_MAX_OVERZOOM)
                                .build()
                        } else fitted
                        map.animateCamera(CameraUpdateFactory.newCameraPosition(capped))
                    }
                } else if (snapshot?.snapped != null && !first_nav_camera_done.value) {
                    first_nav_camera_done.value = true
                    // cancelTransitions first: a queued preview fit-bounds
                    // (or a stale follow animator) must not fight this move.
                    map.cancelTransitions()
                    map.animateCamera(
                        CameraUpdateFactory.newCameraPosition(
                            CameraPosition.Builder()
                                .target(LatLng(snapshot.snapped.lat, snapshot.snapped.lon))
                                .zoom(NAV_ZOOM)
                                // No bearing from the chip yet (a stationary
                                // first fix): keep whatever heading the
                                // camera had rather than snapping to north.
                                .bearing(snapshot.bearing ?: map.cameraPosition.bearing)
                                .build(),
                        )
                    )
                }
"""
once(old_camera, new_camera, "initial navigation camera block")

# Keep drawing the puck while the overview is open, but do not steal the
# camera back until the user taps "return to navigation".
once(
    "    LaunchedEffect(loaded_style) {\n        val map = map_libre ?: return@LaunchedEffect\n"
    "        NavigationCoordinator.livePosition.filterNotNull().collect { fused ->\n",
    "    LaunchedEffect(loaded_style, showFullRoute) {\n        val map = map_libre ?: return@LaunchedEffect\n"
    "        NavigationCoordinator.livePosition.filterNotNull().collect { fused ->\n",
    "live camera effect key",
)
once(
    "            if ((fused.fixAgeMillis() ?: Long.MAX_VALUE) >= 20_000L) return@collect\n"
    "            map.cancelTransitions()\n",
    "            if ((fused.fixAgeMillis() ?: Long.MAX_VALUE) >= 20_000L) return@collect\n"
    "            if (showFullRoute) return@collect\n"
    "            map.cancelTransitions()\n",
    "live camera overview guard",
)

target.write_text(source, encoding="utf-8")
print("Added Neshan traffic shortcut and full-route overview/return button")
