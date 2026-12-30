import CoreLocation
import MapboxMaps
import Shared
import UIKit

/// The Mapbox map, handed to the shared code (which cannot call Mapbox's Swift SDK itself).
final class MapboxMapProvider: MapViewProvider {
    func makeMap(
        onCenter: @escaping (KotlinDouble, KotlinDouble) -> Void,
        onReady: @escaping () -> Void,
        onPin: @escaping (String) -> Void
    ) -> MapViewHandle {
        MapboxMapHandle(onCenter: { center in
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
    private var loadObserver: AnyCancelable?
    private var drawnEnds: [CLLocationCoordinate2D?] = [nil, nil]

    var view: UIView { map }

    init(
        onCenter: @escaping (CLLocationCoordinate2D) -> Void,
        onReady: @escaping () -> Void,
        onPin: @escaping (String) -> Void
    ) {
        self.onPin = onPin
        // Lines first, so pins are drawn above them.
        lines = map.annotations.makePolylineAnnotationManager()
        lines.lineCap = .round
        pins = map.annotations.makePointAnnotationManager()
        pins.iconAllowOverlap = true
        areaLines = map.annotations.makePolylineAnnotationManager()
        labels = map.annotations.makePointAnnotationManager()
        labels.iconAllowOverlap = true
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
            let mine = item.id.isEmpty
            var annotation = PointAnnotation(id: "label-\(item.id)", coordinate: item.at.coordinate)
            let fill: UIColor = mine ? .black : item.selected ? .brand : .white
            let text: UIColor = mine || item.selected ? .white : .black
            annotation.image = .init(
                image: labelImage(item, fill: fill, text: text),
                name: "label-\(item.id)-\(item.label)-\(item.detail)-\(item.selected)"
            )
            // Your own marker hangs below its spot, so that it doesn't cover a car there.
            annotation.iconAnchor = mine ? .top : .bottom
            annotation.symbolSortKey = item.selected ? 1 : 0
            annotation.tapHandler = { [onPin] _ in
                onPin(item.id)
                return true
            }
            return annotation
        }
    }

    /// A car with where it is, or "you", in a bubble on a short stem, as on Android.
    private func labelImage(_ item: MapPin, fill: UIColor, text: UIColor) -> UIImage {
        let mine = item.id.isEmpty
        let cut = item.label.count > 24 ? String(item.label.prefix(23)) + "…" : item.label
        let title = NSAttributedString(
            string: cut,
            attributes: [.font: UIFont.boldSystemFont(ofSize: 13), .foregroundColor: text]
        )
        let detail = NSAttributedString(
            string: item.detail,
            attributes: [.font: UIFont.systemFont(ofSize: 11), .foregroundColor: text]
        )
        let car = mine ? nil : UIImage(systemName: "car.fill")?.withTintColor(text, renderingMode: .alwaysOriginal)
        let carWidth: CGFloat = car == nil ? 0 : 24
        let detailHeight = item.detail.isEmpty ? 0 : ceil(detail.size().height)
        let textHeight = ceil(title.size().height) + detailHeight
        let width = ceil(max(title.size().width, detail.size().width)) + carWidth + 22
        let height = textHeight + 12
        let top: CGFloat = mine ? 8 : 0
        return UIGraphicsImageRenderer(size: CGSize(width: width, height: height + 8)).image { _ in
            UIColor.brand.setFill()
            UIBezierPath(rect: CGRect(x: width / 2 - 1.5, y: mine ? 0 : height - 2, width: 3, height: 10)).fill()
            let bubble = UIBezierPath(
                roundedRect: CGRect(x: 1, y: top + 1, width: width - 2, height: height - 2),
                cornerRadius: min(18, (height - 2) / 2)
            )
            fill.setFill()
            bubble.fill()
            UIColor.brand.setStroke()
            bubble.lineWidth = 2
            bubble.stroke()
            car?.draw(in: CGRect(x: 10, y: top + height / 2 - 8, width: 19, height: 16))
            title.draw(at: CGPoint(x: 11 + carWidth, y: top + 6))
            detail.draw(at: CGPoint(x: 11 + carWidth, y: top + 6 + ceil(title.size().height)))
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
