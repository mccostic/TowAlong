import CoreLocation
import MapboxMaps
import Shared
import UIKit

/// The Mapbox map, handed to the shared code (which cannot call Mapbox's Swift SDK itself).
final class MapboxMapProvider: MapViewProvider {
    func makeMap(onCenter: @escaping (KotlinDouble, KotlinDouble) -> Void) -> MapViewHandle {
        MapboxMapHandle { center in
            onCenter(KotlinDouble(value: center.latitude), KotlinDouble(value: center.longitude))
        }
    }
}

private final class MapboxMapHandle: MapViewHandle {
    private let map = MapView(frame: .zero)
    private let lines: PolylineAnnotationManager
    private let markers: CircleAnnotationManager
    private var cameraObserver: AnyCancelable?

    var view: UIView { map }

    init(onCenter: @escaping (CLLocationCoordinate2D) -> Void) {
        // Lines first, so markers are drawn above them.
        lines = map.annotations.makePolylineAnnotationManager()
        markers = map.annotations.makeCircleAnnotationManager()
        cameraObserver = map.mapboxMap.onCameraChanged.observe { [weak map] _ in
            if let center = map?.mapboxMap.cameraState.center { onCenter(center) }
        }
    }

    func show(center: LatLng, zoom: Double, markers points: [LatLng], line: [LatLng]) {
        map.mapboxMap.setCamera(to: CameraOptions(center: center.coordinate, zoom: zoom))
        let accent = StyleColor(.systemBlue)
        if line.count > 1 {
            var road = PolylineAnnotation(lineCoordinates: line.map(\.coordinate))
            road.lineColor = accent
            road.lineWidth = 4
            lines.annotations = [road]
        } else {
            lines.annotations = []
        }
        markers.annotations = points.map { point in
            var marker = CircleAnnotation(centerCoordinate: point.coordinate)
            marker.circleColor = accent
            marker.circleRadius = 8
            marker.circleStrokeColor = StyleColor(.white)
            marker.circleStrokeWidth = 2
            return marker
        }
    }
}

private extension LatLng {
    var coordinate: CLLocationCoordinate2D { CLLocationCoordinate2D(latitude: lat, longitude: lng) }
}
