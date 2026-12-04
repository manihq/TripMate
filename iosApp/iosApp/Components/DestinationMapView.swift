import MapKit
import SwiftUI

/// MapKit map with a marker for a destination, plus a button that opens Apple Maps.
struct DestinationMapView: View {
    let name: String
    let latitude: Double
    let longitude: Double

    private var coordinate: CLLocationCoordinate2D { CLLocationCoordinate2D(latitude: latitude, longitude: longitude) }

    var body: some View {
        VStack(alignment: .leading, spacing: Spacing.sm) {
            Map(initialPosition: .region(MKCoordinateRegion(center: coordinate, latitudinalMeters: 20_000, longitudinalMeters: 20_000))) {
                Marker(name, systemImage: "mappin", coordinate: coordinate).tint(Brand.sunset)
            }
            .mapControls { MapCompass() }
            .frame(height: 220)
            .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
            .accessibilityLabel("Map of \(name)")

            Button {
                let item = MKMapItem(placemark: MKPlacemark(coordinate: coordinate))
                item.name = name
                item.openInMaps()
            } label: {
                Label("Open in Maps", systemImage: "map")
            }
            .buttonStyle(.bordered)
            .tint(Brand.ocean)
        }
    }
}
