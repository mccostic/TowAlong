package com.towalong.app.maps

/**
 * The app's own map: warm land, white streets, highways in a tint of the brand's orange, and only the names
 * needed to find the way, so that markers stand out. It draws Mapbox's street data; every colour is set here.
 */
internal const val TOWALONG_MAP_STYLE = """
{"version":8,"name":"TowAlong","glyphs":"mapbox://fonts/mapbox/{fontstack}/{range}.pbf","sources":{"streets":{"type":"vector","url":"mapbox://mapbox.mapbox-streets-v8"}},"layers":[
    {"id":"land","type":"background","paint":{"background-color":"#F4F2EE"}},
    {"id":"green","type":"fill","source":"streets","source-layer":"landuse","filter":["match",["get","class"],["park","grass","wood","scrub","pitch","cemetery"],true,false],"paint":{"fill-color":"#DFEBD6"}},
    {"id":"water","type":"fill","source":"streets","source-layer":"water","paint":{"fill-color":"#BFD9EC"}},
    {"id":"river","type":"line","source":"streets","source-layer":"waterway","paint":{"line-color":"#BFD9EC","line-width":["interpolate",["exponential",1.5],["zoom"],8,0.5,16,4]}},
    {"id":"building","type":"fill","source":"streets","source-layer":"building","minzoom":15,"paint":{"fill-color":"#E8E4DD"}},
    {"id":"street-casing","type":"line","source":"streets","source-layer":"road","filter":["match",["get","class"],["street","street_limited","service","track"],true,false],"minzoom":11,"layout":{"line-cap":"round","line-join":"round"},"paint":{"line-color":"#E4E0D9","line-width":["interpolate",["exponential",1.5],["zoom"],11,2.5,14,5,18,20]}},
    {"id":"main-road-casing","type":"line","source":"streets","source-layer":"road","filter":["match",["get","class"],["primary","secondary","tertiary","primary_link","secondary_link","tertiary_link"],true,false],"minzoom":0,"layout":{"line-cap":"round","line-join":"round"},"paint":{"line-color":"#D9D3CA","line-width":["interpolate",["exponential",1.5],["zoom"],6,2.6,12,5,18,28]}},
    {"id":"highway-casing","type":"line","source":"streets","source-layer":"road","filter":["match",["get","class"],["motorway","trunk","motorway_link","trunk_link"],true,false],"minzoom":0,"layout":{"line-cap":"round","line-join":"round"},"paint":{"line-color":"#F0AC74","line-width":["interpolate",["exponential",1.5],["zoom"],5,2.8,12,6,18,32]}},
    {"id":"street","type":"line","source":"streets","source-layer":"road","filter":["match",["get","class"],["street","street_limited","service","track"],true,false],"minzoom":11,"layout":{"line-cap":"round","line-join":"round"},"paint":{"line-color":"#FFFFFF","line-width":["interpolate",["exponential",1.5],["zoom"],11,0.5,14,3,18,18]}},
    {"id":"main-road","type":"line","source":"streets","source-layer":"road","filter":["match",["get","class"],["primary","secondary","tertiary","primary_link","secondary_link","tertiary_link"],true,false],"minzoom":0,"layout":{"line-cap":"round","line-join":"round"},"paint":{"line-color":"#FFFFFF","line-width":["interpolate",["exponential",1.5],["zoom"],6,0.6,12,3,18,26]}},
    {"id":"highway","type":"line","source":"streets","source-layer":"road","filter":["match",["get","class"],["motorway","trunk","motorway_link","trunk_link"],true,false],"minzoom":0,"layout":{"line-cap":"round","line-join":"round"},"paint":{"line-color":"#FFD3AD","line-width":["interpolate",["exponential",1.5],["zoom"],5,0.8,12,4,18,30]}},
    {"id":"road-name","type":"symbol","source":"streets","source-layer":"road","minzoom":12,"layout":{"text-field":["get","name"],"text-font":["DIN Pro Medium","Arial Unicode MS Regular"],"text-size":11,"symbol-placement":"line"},"paint":{"text-color":"#6B6F7B","text-halo-color":"#FFFFFF","text-halo-width":1.2}},
    {"id":"water-name","type":"symbol","source":"streets","source-layer":"natural_label","filter":["match",["get","class"],["water","sea","ocean","bay","river","reservoir"],true,false],"layout":{"text-field":["get","name"],"text-font":["DIN Pro Medium","Arial Unicode MS Regular"],"text-size":12},"paint":{"text-color":"#4F7796","text-halo-color":"#FFFFFF","text-halo-width":1.2}},
    {"id":"place-name","type":"symbol","source":"streets","source-layer":"place_label","filter":["match",["get","class"],["settlement","settlement_subdivision"],true,false],"layout":{"text-field":["get","name"],"text-font":["DIN Pro Medium","Arial Unicode MS Regular"],"text-size":["interpolate",["exponential",1.5],["zoom"],6,11,12,18]},"paint":{"text-color":"#2F3342","text-halo-color":"#FFFFFF","text-halo-width":1.2}}
]}
"""
