package com.towalong.app.maps

/** The same colours as [TOWALONG_MAP_STYLE], in the form Google's map takes. */
internal const val GOOGLE_MAP_STYLE = """
[
    {"elementType":"geometry","stylers":[{"color":"#F4F2EE"}]},
    {"elementType":"labels.icon","stylers":[{"visibility":"off"}]},
    {"elementType":"labels.text.fill","stylers":[{"color":"#6B6F7B"}]},
    {"elementType":"labels.text.stroke","stylers":[{"color":"#FFFFFF"}]},
    {"featureType":"poi","stylers":[{"visibility":"off"}]},
    {"featureType":"poi.park","elementType":"geometry","stylers":[{"visibility":"on"},{"color":"#DFEBD6"}]},
    {"featureType":"transit","stylers":[{"visibility":"off"}]},
    {"featureType":"water","elementType":"geometry","stylers":[{"color":"#BFD9EC"}]},
    {"featureType":"water","elementType":"labels.text.fill","stylers":[{"color":"#4F7796"}]},
    {"featureType":"road","elementType":"geometry.fill","stylers":[{"color":"#FFFFFF"}]},
    {"featureType":"road.arterial","elementType":"geometry.stroke","stylers":[{"color":"#D9D3CA"}]},
    {"featureType":"road.highway","elementType":"geometry.fill","stylers":[{"color":"#FFD3AD"}]},
    {"featureType":"road.highway","elementType":"geometry.stroke","stylers":[{"color":"#F0AC74"}]},
    {"featureType":"administrative.locality","elementType":"labels.text.fill","stylers":[{"color":"#2F3342"}]}
]
"""
