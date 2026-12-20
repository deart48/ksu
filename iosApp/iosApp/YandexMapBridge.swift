import Foundation
import UIKit
import Shared
#if canImport(YandexMapsMobile)
import YandexMapsMobile
#endif

enum YandexMapBridge {
    static func configureIfAvailable() {
        #if canImport(YandexMapsMobile)
        let apiKey = (Bundle.main.object(forInfoDictionaryKey: "MAPKIT_API_KEY") as? String)?
            .trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        guard !apiKey.isEmpty, !apiKey.hasPrefix("$(") else { return }

        YMKMapKit.setApiKey(apiKey)
        YMKMapKit.sharedInstance().onStart()

        IosMapKitBridge.shared.mapAdapterFactory = { lat, lon, zoom, onPinClick in
            YandexMapViewAdapter(
                initialLat: lat.doubleValue,
                initialLon: lon.doubleValue,
                initialZoom: zoom.floatValue,
                onPinClick: { id in _ = onPinClick(id) }
            )
        }
        #endif
    }
}

#if canImport(YandexMapsMobile)
private final class YandexMapViewAdapter: NSObject, IosMapViewAdapter, YMKMapObjectTapListener {
    private let mapView: YMKMapView
    private let onPinClick: (String) -> Void
    private var placemarks: [String: YMKPlacemarkMapObject] = [:]
    private var routeObject: YMKPolylineMapObject?
    private var userPlacemark: YMKPlacemarkMapObject?

    var view: UIView { mapView }

    init(initialLat: Double, initialLon: Double, initialZoom: Float, onPinClick: @escaping (String) -> Void) {
        self.mapView = YMKMapView(frame: .zero)
        self.onPinClick = onPinClick
        super.init()

        let target = YMKPoint(latitude: initialLat, longitude: initialLon)
        let position = YMKCameraPosition(target: target, zoom: initialZoom, azimuth: 0, tilt: 0)
        mapView.mapWindow.map.move(with: position)
    }

    func updatePins(pins: [MapPin]) {
        let mapObjects = mapView.mapWindow.map.mapObjects
        let incomingIds = Set(pins.map { $0.id })
        for (id, pm) in placemarks where !incomingIds.contains(id) {
            mapObjects.remove(with: pm)
            placemarks.removeValue(forKey: id)
        }

        for pin in pins {
            let point = YMKPoint(latitude: pin.latitude, longitude: pin.longitude)
            if let existing = placemarks[pin.id] {
                existing.geometry = point
            } else {
                let pm = mapObjects.addPlacemark(with: point)
                pm.userData = pin.id
                pm.addTapListener(with: self)
                placemarks[pin.id] = pm
            }
        }
    }

    func updateRoute(routePoints: [GeoPoint]) {
        let mapObjects = mapView.mapWindow.map.mapObjects
        if let prev = routeObject {
            mapObjects.remove(with: prev)
            routeObject = nil
        }
        guard routePoints.count >= 2 else { return }
        let points = routePoints.map { YMKPoint(latitude: $0.latitude, longitude: $0.longitude) }
        let poly = YMKPolyline(points: points)
        let line = mapObjects.addPolyline(with: poly)
        line.setStrokeColorWith(UIColor(red: 1.0, green: 0.92, blue: 0.36, alpha: 1.0))
        line.strokeWidth = 5
        routeObject = line
    }

    func updateUserLocation(userLocation: GeoPoint?) {
        let mapObjects = mapView.mapWindow.map.mapObjects
        guard let loc = userLocation else {
            if let prev = userPlacemark {
                mapObjects.remove(with: prev)
                userPlacemark = nil
            }
            return
        }
        let point = YMKPoint(latitude: loc.latitude, longitude: loc.longitude)
        if let existing = userPlacemark {
            existing.geometry = point
        } else {
            userPlacemark = mapObjects.addPlacemark(with: point)
        }
    }

    func focus(target: GeoPoint) {
        let zoom = max(mapView.mapWindow.map.cameraPosition.zoom, 13.5)
        let pos = YMKCameraPosition(
            target: YMKPoint(latitude: target.latitude, longitude: target.longitude),
            zoom: zoom,
            azimuth: 0,
            tilt: 0
        )
        mapView.mapWindow.map.move(
            with: pos,
            animation: YMKAnimation(type: .smooth, duration: 0.35),
            cameraCallback: nil
        )
    }

    func onMapObjectTap(with mapObject: YMKMapObject, point: YMKPoint) -> Bool {
        if let id = mapObject.userData as? String {
            onPinClick(id)
            return true
        }
        return false
    }
}
#endif
