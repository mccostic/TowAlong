import CoreLocation
import MapboxMaps
import Shared
import UIKit

/// The Mapbox map, handed to the shared code (which cannot call Mapbox's Swift SDK itself).
final class MapboxMapProvider: MapViewProvider {
    func makeMap(
        style: String,
        onCenter: @escaping (KotlinDouble, KotlinDouble) -> Void,
        onReady: @escaping () -> Void,
        onPin: @escaping (String) -> Void,
        onDrag: @escaping () -> Void
    ) -> MapViewHandle {
        MapboxMapHandle(style: style, onCenter: { center in
            onCenter(KotlinDouble(value: center.latitude), KotlinDouble(value: center.longitude))
        }, onReady: onReady, onPin: onPin, onDrag: onDrag)
    }
}

private final class MapboxMapHandle: MapViewHandle {
    private let map = MapView(frame: .zero)
    private let lines: PolylineAnnotationManager
    private let pins: PointAnnotationManager
    private let labels: PointAnnotationManager
    private let trucks: PointAnnotationManager
    private let stopPins: PointAnnotationManager
    private let onPin: (String) -> Void
    private let drags: DragWatcher
    private var cameraObserver: AnyCancelable?
    private var tapObserver: AnyCancelable?
    private var loadObserver: AnyCancelable?
    private var drawnEnds: [CLLocationCoordinate2D?] = [nil, nil]

    var view: UIView { map }

    init(
        style: String,
        onCenter: @escaping (CLLocationCoordinate2D) -> Void,
        onReady: @escaping () -> Void,
        onPin: @escaping (String) -> Void,
        onDrag: @escaping () -> Void
    ) {
        self.onPin = onPin
        // The map holds its delegate weakly, so it is kept here.
        drags = DragWatcher(onDrag)
        map.gestures.delegate = drags
        map.mapboxMap.styleJSON = style
        // Lines first, so pins are drawn above them.
        lines = map.annotations.makePolylineAnnotationManager()
        lines.lineCap = .round
        pins = map.annotations.makePointAnnotationManager()
        pins.iconAllowOverlap = true
        labels = map.annotations.makePointAnnotationManager()
        labels.iconAllowOverlap = true
        stopPins = map.annotations.makePointAnnotationManager()
        stopPins.iconAllowOverlap = true
        // Made last, so the truck is drawn over everything else.
        trucks = map.annotations.makePointAnnotationManager()
        trucks.iconAllowOverlap = true
        trucks.iconRotationAlignment = .map
        // A press on the map itself, not on a car, puts away whatever was picked.
        tapObserver = map.gestures.onMapTap.observe { _ in onPin("") }
        loadObserver = map.mapboxMap.onMapLoaded.observeNext { _ in onReady() }
        cameraObserver = map.mapboxMap.onCameraChanged.observe { [weak map] _ in
            if let center = map?.mapboxMap.cameraState.center { onCenter(center) }
        }
    }

    func fit(points: [LatLng], top: Double, left: Double, bottom: Double, right: Double, maxZoom: Double) {
        // The overview works the zoom out from the size of the map, once it has one.
        let options = OverviewViewportStateOptions(
            geometry: LineString(points.map(\.coordinate)),
            geometryPadding: UIEdgeInsets(top: top, left: left, bottom: bottom, right: right),
            maxZoom: maxZoom
        )
        map.viewport.transition(to: map.viewport.makeOverviewViewportState(options: options))
    }

    func moveCamera(center: LatLng, zoom: Double) {
        map.viewport.idle()
        map.mapboxMap.setCamera(to: CameraOptions(center: center.coordinate, zoom: zoom))
    }

    func zoomBy(delta: Double) {
        // Or the overview would take the camera back.
        map.viewport.idle()
        map.camera.ease(to: CameraOptions(zoom: map.mapboxMap.cameraState.zoom + delta), duration: 0.25)
    }

    func follow(center: LatLng, zoom: Double) {
        map.viewport.idle()
        let closer = max(map.mapboxMap.cameraState.zoom, zoom)
        map.mapboxMap.setCamera(to: CameraOptions(center: center.coordinate, zoom: closer))
    }

    func draw(pickup: LatLng?, dropoff: LatLng?, line: [LatLng]) {
        if line.count > 1 {
            var road = PolylineAnnotation(id: "road", lineCoordinates: line.map(\.coordinate))
            road.lineColor = StyleColor(.brand)
            road.lineWidth = 8
            // Lit by itself: the map's daylight would otherwise dull it.
            road.lineEmissiveStrength = 1
            road.lineBorderColor = StyleColor(.white)
            road.lineBorderWidth = 3
            road.lineJoin = .round
            lines.annotations = [road]
        } else {
            lines.annotations = []
        }
        // The line changes on every frame while it is traced; the pins only when an end does.
        let ends = [pickup?.coordinate, dropoff?.coordinate]
        if zip(ends, drawnEnds).allSatisfy({ $0?.latitude == $1?.latitude && $0?.longitude == $1?.longitude }) { return }
        drawnEnds = ends
        pins.annotations = [
            pickup.map { pin(at: $0, letter: "A", fill: .brand) },
            dropoff.map { pin(at: $0, letter: "B", fill: .black) },
        ].compactMap { $0 }
    }

    func drawTruck(at: LatLng?, heading: Float) {
        guard let at else {
            trucks.annotations = []
            return
        }
        // Heading is measured from north, so the map is kept that way up.
        map.gestures.options.rotateEnabled = false
        map.gestures.options.pitchEnabled = false
        var truck = PointAnnotation(id: "truck", coordinate: at.coordinate)
        if let image = UIImage(named: "map_tow_truck") { truck.image = .init(image: image, name: "tow-truck") }
        // The picture is 48 points wide by 88; half of that, as on Android.
        truck.iconSize = 0.5
        truck.iconRotate = Double(heading)
        trucks.annotations = [truck]
    }

    func drawStops(stops: [LatLng]) {
        stopPins.annotations = stops.enumerated().map { index, at in
            var annotation = pin(at: at, letter: "\(index + 1)", fill: .brand)
            annotation.tapHandler = { [onPin] _ in
                onPin("\(index)")
                return true
            }
            return annotation
        }
    }

    func drawCars(pins: [MapPin], browsing: Bool) {
        // Looking around for cars, the map stays north up, which keeps them pointing right.
        if browsing {
            map.gestures.options.rotateEnabled = false
            map.gestures.options.pitchEnabled = false
        }
        labels.annotations = pins.map { item in
            var annotation = PointAnnotation(id: "label-\(item.id)", coordinate: item.at.coordinate)
            annotation.image = .init(
                image: carImage(item),
                name: "\(item.tow ? "tow" : "car")-\(item.heading)-\(item.selected)"
            )
            annotation.iconAnchor = .center
            annotation.symbolSortKey = item.selected ? 1 : 0
            annotation.tapHandler = { [onPin] _ in
                onPin(item.id)
                return true
            }
            return annotation
        }
    }

    /// A car seen from above, turned to its heading, as on Android. The one picked has a glow under it.
    private func carImage(_ item: MapPin) -> UIImage {
        // Room for the car to turn in.
        let box = CGSize(width: 62, height: 62)
        return UIGraphicsImageRenderer(size: box).image { renderer in
            let context = renderer.cgContext
            if item.selected {
                UIColor.brand.withAlphaComponent(0.3).setFill()
                UIBezierPath(ovalIn: CGRect(origin: .zero, size: box)).fill()
            }
            context.translateBy(x: box.width / 2, y: box.height / 2)
            context.rotate(by: CGFloat(item.heading) * .pi / 180)
            if item.tow {
                UIImage(named: "map_tow_truck")?.draw(in: CGRect(x: -12, y: -22, width: 24, height: 44))
            } else {
                UIImage(named: "map_car")?.draw(in: CGRect(x: -16, y: -29.5, width: 32, height: 59))
            }
        }
    }

    private func pin(at point: LatLng, letter: String, fill: UIColor) -> PointAnnotation {
        var annotation = PointAnnotation(id: letter, coordinate: point.coordinate)
        annotation.image = .init(image: pinImage(letter: letter, fill: fill), name: "pin-\(letter)")
        annotation.iconAnchor = .bottom
        return annotation
    }

    /// A lettered circle on a short stem, as on Android.
    private func pinImage(letter: String, fill: UIColor) -> UIImage {
        UIGraphicsImageRenderer(size: CGSize(width: 32, height: 42)).image { _ in
            fill.setFill()
            UIBezierPath(rect: CGRect(x: 14.5, y: 30, width: 3, height: 12)).fill()
            let circle = UIBezierPath(ovalIn: CGRect(x: 1, y: 1, width: 30, height: 30))
            circle.fill()
            UIColor.white.setStroke()
            circle.lineWidth = 2
            circle.stroke()
            let text = NSAttributedString(
                string: letter,
                attributes: [.font: UIFont.boldSystemFont(ofSize: 15), .foregroundColor: UIColor.white]
            )
            let size = text.size()
            text.draw(at: CGPoint(x: 16 - size.width / 2, y: 16 - size.height / 2))
        }
    }
}

private final class DragWatcher: NSObject, GestureManagerDelegate {
    private let onDrag: () -> Void

    init(_ onDrag: @escaping () -> Void) {
        self.onDrag = onDrag
    }

    func gestureManager(_ gestureManager: GestureManager, didBegin gestureType: GestureType) {
        if gestureType == .pan { onDrag() }
    }

    func gestureManager(_ gestureManager: GestureManager, didEnd gestureType: GestureType, willAnimate: Bool) {}

    func gestureManager(_ gestureManager: GestureManager, didEndAnimatingFor gestureType: GestureType) {}
}

private extension UIColor {
    /// The design system's route colour.
    static let brand = UIColor(red: 1, green: 0x5A / 255, blue: 0, alpha: 1)
}

private extension LatLng {
    var coordinate: CLLocationCoordinate2D { CLLocationCoordinate2D(latitude: lat, longitude: lng) }
}
