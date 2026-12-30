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
        onPin: @escaping (String) -> Void
    ) -> MapViewHandle {
        MapboxMapHandle(style: style, onCenter: { center in
            onCenter(KotlinDouble(value: center.latitude), KotlinDouble(value: center.longitude))
        }, onReady: onReady, onPin: onPin)
    }
}

private final class MapboxMapHandle: MapViewHandle {
    private let map = MapView(frame: .zero)
    private let lines: PolylineAnnotationManager
    private let pins: PointAnnotationManager
    private let areaLines: PolylineAnnotationManager
    private let labels: PointAnnotationManager
    private let onPin: (String) -> Void
    private var cameraObserver: AnyCancelable?
    private var tapObserver: AnyCancelable?
    private var loadObserver: AnyCancelable?
    private var drawnEnds: [CLLocationCoordinate2D?] = [nil, nil]

    var view: UIView { map }

    init(
        style: String,
        onCenter: @escaping (CLLocationCoordinate2D) -> Void,
        onReady: @escaping () -> Void,
        onPin: @escaping (String) -> Void
    ) {
        self.onPin = onPin
        map.mapboxMap.styleJSON = style
        // Lines first, so pins are drawn above them.
        lines = map.annotations.makePolylineAnnotationManager()
        lines.lineCap = .round
        pins = map.annotations.makePointAnnotationManager()
        pins.iconAllowOverlap = true
        areaLines = map.annotations.makePolylineAnnotationManager()
        labels = map.annotations.makePointAnnotationManager()
        labels.iconAllowOverlap = true
        // A press on the map itself, not on a car, puts away whatever was picked.
        tapObserver = map.gestures.onMapTap.observe { _ in onPin("") }
        loadObserver = map.mapboxMap.onMapLoaded.observeNext { _ in onReady() }
        cameraObserver = map.mapboxMap.onCameraChanged.observe { [weak map] _ in
            if let center = map?.mapboxMap.cameraState.center { onCenter(center) }
        }
    }

    func moveCamera(center: LatLng, zoom: Double) {
        map.mapboxMap.setCamera(to: CameraOptions(center: center.coordinate, zoom: zoom))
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

    func drawArea(edge: [LatLng], pins: [MapPin]) {
        // Looking around an area, the map stays north up, which keeps the vehicles on it pointing right.
        if !edge.isEmpty {
            map.gestures.options.rotateEnabled = false
            map.gestures.options.pitchEnabled = false
        }
        if edge.count > 1 {
            var ring = PolylineAnnotation(id: "area", lineCoordinates: edge.map(\.coordinate))
            ring.lineColor = StyleColor(.brand)
            ring.lineWidth = 2
            ring.lineEmissiveStrength = 1
            areaLines.annotations = [ring]
        } else {
            areaLines.annotations = []
        }
        labels.annotations = pins.map { item in
            var annotation = PointAnnotation(id: "label-\(item.id)", coordinate: item.at.coordinate)
            annotation.image = .init(
                image: carImage(item),
                name: "car-\(item.id)-\(item.label)-\(item.detail)-\(item.heading)-\(item.selected)"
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

    /// A car seen from above, turned to its heading, with its words in a small plate below, as on Android. The
    /// car is in the middle of the picture, which is what sits on the spot.
    private func carImage(_ item: MapPin) -> UIImage {
        let fill: UIColor = item.selected ? .brand : .white
        let text: UIColor = item.selected ? .white : .black
        let style: [NSAttributedString.Key: Any] = [.font: UIFont.systemFont(ofSize: 11, weight: .medium), .foregroundColor: text]
        let cut = item.label.count > 24 ? String(item.label.prefix(23)) + "…" : item.label
        let lines = [cut, item.detail].filter { !$0.isEmpty }.map { NSAttributedString(string: $0, attributes: style) }
        let lineHeight = ceil(lines.first?.size().height ?? 0)
        let plateWidth = ceil(lines.map { $0.size().width }.max() ?? 0) + 16
        let plateHeight = lineHeight * CGFloat(lines.count) + 6
        // Room for the car to turn in.
        let box: CGFloat = 62
        let size = CGSize(width: max(plateWidth, box), height: box + plateHeight * 2)
        return UIGraphicsImageRenderer(size: size).image { renderer in
            let context = renderer.cgContext
            context.saveGState()
            context.translateBy(x: size.width / 2, y: size.height / 2)
            context.rotate(by: CGFloat(item.heading) * .pi / 180)
            UIImage(named: "map_car")?.draw(in: CGRect(x: -16, y: -29.5, width: 32, height: 59))
            context.restoreGState()

            let top = plateHeight + box
            fill.setFill()
            UIBezierPath(
                roundedRect: CGRect(x: (size.width - plateWidth) / 2, y: top, width: plateWidth, height: plateHeight),
                cornerRadius: 10
            ).fill()
            for (row, line) in lines.enumerated() {
                line.draw(at: CGPoint(x: (size.width - line.size().width) / 2, y: top + 3 + lineHeight * CGFloat(row)))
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

private extension UIColor {
    /// The design system's route colour.
    static let brand = UIColor(red: 1, green: 0x5A / 255, blue: 0, alpha: 1)
}

private extension LatLng {
    var coordinate: CLLocationCoordinate2D { CLLocationCoordinate2D(latitude: lat, longitude: lng) }
}
