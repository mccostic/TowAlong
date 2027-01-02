import CoreLocation
import GoogleMaps
import Shared
import UIKit

/// The Google map, handed to the shared code as the Mapbox one is (see MapboxMapProvider).
final class GoogleMapProvider: MapViewProvider {
    func makeMap(
        style: String,
        onCenter: @escaping (KotlinDouble, KotlinDouble) -> Void,
        onReady: @escaping () -> Void,
        onPin: @escaping (String) -> Void,
        onDrag: @escaping () -> Void
    ) -> MapViewHandle {
        GoogleMapHandle(style: style, onCenter: { center in
            onCenter(KotlinDouble(value: center.latitude), KotlinDouble(value: center.longitude))
        }, onReady: onReady, onPin: onPin, onDrag: onDrag)
    }
}

/// Google counts zoom from tiles half the size of Mapbox's, which the shared code speaks in.
private let zoomOffset: Float = 1

/// Holds the map, and says when it has a size: fitting before then would get the zoom wrong.
private final class SizedView: UIView {
    var onLayout: (() -> Void)?

    override func layoutSubviews() {
        super.layoutSubviews()
        subviews.first?.frame = bounds
        if !bounds.isEmpty { onLayout?() }
    }
}

private final class GoogleMapHandle: NSObject, MapViewHandle, GMSMapViewDelegate {
    private let container = SizedView()
    private let map = GMSMapView(options: GMSMapViewOptions())
    private let onCenter: (CLLocationCoordinate2D) -> Void
    private var onReady: (() -> Void)?
    private let onPin: (String) -> Void
    private let onDrag: () -> Void
    private var lines: [GMSPolyline] = []
    private var ends: [GMSMarker] = []
    private var cars: [GMSMarker] = []
    private var stopPins: [GMSMarker] = []
    private var truck: GMSMarker?
    private var drawnEnds: [CLLocationCoordinate2D?] = [nil, nil]
    private var pendingFit: (() -> Void)?

    var view: UIView { container }

    init(
        style: String,
        onCenter: @escaping (CLLocationCoordinate2D) -> Void,
        onReady: @escaping () -> Void,
        onPin: @escaping (String) -> Void,
        onDrag: @escaping () -> Void
    ) {
        self.onCenter = onCenter
        self.onReady = onReady
        self.onPin = onPin
        self.onDrag = onDrag
        super.init()
        map.mapStyle = try? GMSMapStyle(jsonString: style)
        map.delegate = self
        container.addSubview(map)
        container.onLayout = { [weak self] in
            let fit = self?.pendingFit
            self?.pendingFit = nil
            fit?()
        }
    }

    func fit(points: [LatLng], top: Double, left: Double, bottom: Double, right: Double, maxZoom: Double) {
        let apply = { [weak self] in
            guard let self else { return }
            var bounds = GMSCoordinateBounds()
            for point in points { bounds = bounds.includingCoordinate(point.coordinate) }
            let insets = UIEdgeInsets(top: top, left: left, bottom: bottom, right: right)
            self.map.moveCamera(GMSCameraUpdate.fit(bounds, with: insets))
            let closest = Float(maxZoom) + zoomOffset
            if self.map.camera.zoom > closest { self.map.moveCamera(GMSCameraUpdate.zoom(to: closest)) }
        }
        if container.bounds.isEmpty { pendingFit = apply } else { apply() }
    }

    func moveCamera(center: LatLng, zoom: Double) {
        pendingFit = nil
        map.moveCamera(GMSCameraUpdate.setTarget(center.coordinate, zoom: Float(zoom) + zoomOffset))
    }

    func zoomBy(delta: Double) {
        map.animate(with: GMSCameraUpdate.zoom(by: Float(delta)))
    }

    func follow(center: LatLng, zoom: Double) {
        pendingFit = nil
        // A zoom of nothing leaves it as it is.
        let closer = zoom > 0 ? max(map.camera.zoom, Float(zoom) + zoomOffset) : map.camera.zoom
        map.moveCamera(GMSCameraUpdate.setTarget(center.coordinate, zoom: closer))
    }

    func draw(pickup: LatLng?, dropoff: LatLng?, line: [LatLng]) {
        lines.forEach { $0.map = nil }
        lines = []
        if line.count > 1 {
            let path = GMSMutablePath()
            line.forEach { path.add($0.coordinate) }
            // A white line under the coloured one edges it.
            for (i, (color, width)) in [(UIColor.white, CGFloat(7)), (UIColor.route, CGFloat(4))].enumerated() {
                let road = GMSPolyline(path: path)
                road.strokeColor = color
                road.strokeWidth = width
                road.zIndex = Int32(i)
                road.map = map
                lines.append(road)
            }
        }
        // The line changes on every frame while it is traced; the pins only when an end does.
        let now = [pickup?.coordinate, dropoff?.coordinate]
        if zip(now, drawnEnds).allSatisfy({ $0?.latitude == $1?.latitude && $0?.longitude == $1?.longitude }) { return }
        drawnEnds = now
        ends.forEach { $0.map = nil }
        ends = [
            pickup.map { end(at: $0, letter: "A", fill: .route) },
            dropoff.map { end(at: $0, letter: "B", fill: .black) },
        ].compactMap { $0 }
    }

    func drawTruck(at: LatLng?, heading: Float) {
        guard let at else {
            truck?.map = nil
            truck = nil
            return
        }
        // Heading is measured from north, so the map is kept that way up.
        keepNorthUp()
        let marker = truck ?? GMSMarker()
        if truck == nil {
            marker.icon = picture("map_tow_truck", size: CGSize(width: 24, height: 44))
            marker.groundAnchor = CGPoint(x: 0.5, y: 0.5)
            marker.isFlat = true
            marker.zIndex = 5
            truck = marker
        }
        marker.position = at.coordinate
        marker.rotation = CLLocationDegrees(heading)
        marker.map = map
    }

    func drawStops(stops: [LatLng]) {
        stopPins.forEach { $0.map = nil }
        stopPins = stops.enumerated().map { index, at in
            let marker = end(at: at, letter: "\(index + 1)", fill: .route)
            marker.userData = "\(index)"
            return marker
        }
    }

    func drawCars(pins: [MapPin], browsing: Bool) {
        // Looking around for cars, the map stays north up, which keeps them pointing right.
        if browsing { keepNorthUp() }
        cars.forEach { $0.map = nil }
        cars = pins.map { item in
            let marker = GMSMarker(position: item.at.coordinate)
            marker.icon = carImage(item)
            marker.groundAnchor = CGPoint(x: 0.5, y: 0.5)
            marker.isFlat = true
            marker.rotation = CLLocationDegrees(item.heading)
            marker.zIndex = item.selected ? 4 : 3
            marker.userData = item.id
            marker.map = map
            return marker
        }
    }

    private func keepNorthUp() {
        map.settings.rotateGestures = false
        map.settings.tiltGestures = false
    }

    // MARK: GMSMapViewDelegate

    func mapView(_ mapView: GMSMapView, willMove gesture: Bool) {
        if gesture { onDrag() }
    }

    func mapView(_ mapView: GMSMapView, didChange position: GMSCameraPosition) {
        onCenter(position.target)
    }

    // A press on the map itself, not on a car, puts away whatever was picked.
    func mapView(_ mapView: GMSMapView, didTapAt coordinate: CLLocationCoordinate2D) {
        onPin("")
    }

    func mapView(_ mapView: GMSMapView, didTap marker: GMSMarker) -> Bool {
        if let id = marker.userData as? String { onPin(id) }
        return true
    }

    func mapViewDidFinishTileRendering(_ mapView: GMSMapView) {
        onReady?()
        onReady = nil
    }

    // MARK: Pictures

    private func picture(_ name: String, size: CGSize) -> UIImage {
        UIGraphicsImageRenderer(size: size).image { _ in
            UIImage(named: name)?.draw(in: CGRect(origin: .zero, size: size))
        }
    }

    /// A car seen from above; the marker turns it. The one picked has a glow under it.
    private func carImage(_ item: MapPin) -> UIImage {
        let box = CGSize(width: 62, height: 62)
        return UIGraphicsImageRenderer(size: box).image { _ in
            if item.selected {
                UIColor.route.withAlphaComponent(0.3).setFill()
                UIBezierPath(ovalIn: CGRect(origin: .zero, size: box)).fill()
            }
            if item.tow {
                UIImage(named: "map_tow_truck")?.draw(in: CGRect(x: 19, y: 9, width: 24, height: 44))
            } else {
                UIImage(named: "map_car")?.draw(in: CGRect(x: 15, y: 1.5, width: 32, height: 59))
            }
        }
    }

    /// A lettered circle on a short stem, standing on [point].
    private func end(at point: LatLng, letter: String, fill: UIColor) -> GMSMarker {
        let marker = GMSMarker(position: point.coordinate)
        marker.icon = UIGraphicsImageRenderer(size: CGSize(width: 32, height: 42)).image { _ in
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
        marker.zIndex = 2
        marker.map = map
        return marker
    }
}

private extension UIColor {
    /// The design system's route colour.
    static let route = UIColor(red: 1, green: 0x5A / 255, blue: 0, alpha: 1)
}

private extension LatLng {
    var coordinate: CLLocationCoordinate2D { CLLocationCoordinate2D(latitude: lat, longitude: lng) }
}
