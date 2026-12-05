package com.danemadsen.atlas

import android.content.Context
import android.util.Log
import android.widget.Toast
import com.danemadsen.atlas.data.RegionInfo
import com.danemadsen.atlas.data.RegionStore
import com.danemadsen.atlas.graph.GraphBuildManager
import com.danemadsen.atlas.pmtiles.PmtilesReader
import com.danemadsen.atlas.routing.GraphBuildCoordinator
import com.danemadsen.atlas.search.SearchCoordinator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipFile

/**
 * Installs the Varamin map and its matching prebuilt routing/search data
 * from APK assets. No network access or user import step is required.
 */
object VaraminOfflineSeed {
    private const val TAG = "VaraminOfflineSeed"
    private const val REGION_ID = "varamin-city"
    private const val PREFS = "varamin_offline_seed"
    private const val ERROR_KEY = "install_error"

    /** Shows the previous offline-data installation failure once, on the UI thread. */
    fun showStartupError(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val error = prefs.getString(ERROR_KEY, null) ?: return
        prefs.edit().remove(ERROR_KEY).apply()
        Toast.makeText(context, "خطای نصب اطلاعات مسیریابی: $error", Toast.LENGTH_LONG).show()
    }

    fun install(context: Context) {
        runBlocking {
            withContext(Dispatchers.IO) {
                try {
                    val mapFile = copyAsset(context, "varamin/map.pmtiles",
                        File(RegionStore.regionDir(RegionStore.mapDir(context), REGION_ID), RegionStore.ARCHIVE_NAME))
                    val header = PmtilesReader(mapFile.absolutePath).use { it.header }
                    val region = RegionInfo(
                        id = REGION_ID,
                        displayName = "شهر ورامین",
                        sizeBytes = mapFile.length(),
                        minZoom = header.minZoom,
                        maxZoom = header.maxZoom,
                        // Atlas assigns routing buckets by their 5-degree bucket center.
                        // Varamin is in E50_N35, so the routing ownership bounds
                        // must include that bucket center (52.5, 37.5). The PMTiles
                        // archive itself remains clipped to the city boundary.
                        west = 50.0,
                        south = 35.0,
                        east = 55.0,
                        north = 40.0,
                        centerLon = header.centerLon,
                        centerLat = header.centerLat,
                        centerZoom = header.centerZoom,
                        routingFingerprint = RegionStore.routingFingerprintOf(mapFile),
                        searchFingerprint = RegionStore.searchFingerprintOf(mapFile),
                        importedAtMs = mapFile.lastModified(),
                    )
                    RegionStore.add(context, region)

                    val assetsDir = GraphBuildCoordinator.ensureBuildAssets(context)
                    val graphDir = File(File(context.filesDir, "graph/segments"), REGION_ID)
                    val graphManager = GraphBuildManager(
                        archiveFile = mapFile,
                        segmentsDir = graphDir,
                        workRoot = File(context.cacheDir, "graph-work"),
                        assetsDir = assetsDir,
                    )
                    val routingZip = copyAsset(context, "varamin/routing.zip",
                        File(context.cacheDir, "varamin-routing.zip"))
                    ZipFile(routingZip).use { zip ->
                        val entry = zip.getEntry("routing-data.zip")
                            ?: error("routing-data.zip missing from APK assets")
                        zip.getInputStream(entry).use { graphManager.adoptPrebuiltSegments(it) }
                    }

                    val searchZip = copyAsset(context, "varamin/search.zip",
                        File(context.cacheDir, "varamin-search.zip"))
                    ZipFile(searchZip).use { zip ->
                        val entry = zip.getEntry("search-data.zip")
                            ?: error("search-data.zip missing from APK assets")
                        zip.getInputStream(entry).use {
                            SearchCoordinator.adoptPrebuiltIndex(context, region, it)
                        }
                    }
                    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        .edit().remove(ERROR_KEY).putBoolean("installed", true).apply()
                    Log.i(TAG, "Offline Varamin map, routing and search installed")
                } catch (t: Throwable) {
                    val detail = (t.message ?: t.javaClass.simpleName)
                        .replace(Regex("\\s+"), " ").take(180)
                    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        .edit().putString(ERROR_KEY, detail).putBoolean("installed", false).apply()
                    Log.e(TAG, "Could not install bundled Varamin data", t)
                }
            }
        }
    }

    private fun copyAsset(context: Context, assetName: String, target: File): File {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, target.name + ".tmp")
        context.assets.open(assetName).use { input ->
            tmp.outputStream().use { output -> input.copyTo(output) }
        }
        if (!tmp.renameTo(target)) {
            target.delete()
            check(tmp.renameTo(target)) { "Could not install $assetName" }
        }
        return target
    }
}
