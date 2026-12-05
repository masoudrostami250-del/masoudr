#!/usr/bin/env python3
"""Inject offline OpenStreetMap traffic-calming points into AtlasProfile."""
from pathlib import Path

target = Path(".github/planetiler/AtlasProfile.java")
source = target.read_text(encoding="utf-8")
anchor = '    String number = text(source, "addr:housenumber");'
insert = """    // Keep speed bumps and other mapped traffic-calming devices in a
    // dedicated vector-tile layer so the offline map can render them.
    String trafficCalming = text(source, "traffic_calming");
    String bumpHazard = text(source, "hazard");
    if (trafficCalming != null || "bump".equals(bumpHazard)) {
      String kind = trafficCalming != null ? trafficCalming : "hazard_bump";
      var marker = source.isPoint()
        ? features.point("traffic_calming")
        : features.geometry("traffic_calming", source.worldGeometry().getCentroid());
      marker.setZoomRange(13, 15)
        .setAttr("kind", kind)
        .setAttr("label", "دست‌انداز")
        .setAttr("osm_id", Long.toString(source.id()));
    }

"""
if 'String trafficCalming = text(source, "traffic_calming");' not in source:
    if source.count(anchor) != 1:
        raise Exception("AtlasProfile insertion anchor not found exactly once")
    source = source.replace(anchor, insert + anchor, 1)
    target.write_text(source, encoding="utf-8")
    print("Added traffic_calming vector layer to AtlasProfile")
else:
    print("AtlasProfile already contains traffic_calming layer")
