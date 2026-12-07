# Privacy Policy for Marktive

Effective Date: 2026-12-07
Developer: Aqzey Labs

Marktive is designed to operate locally on your device without ads, analytics tracking, or mandatory accounts.

## Data Stored Locally
- Photos, watermarked outputs, project details, and templates are stored locally on your device (MediaStore and app-private Room database / DataStore).
- Settings backups are exported only when you explicitly choose a destination via Android Storage Access Framework. Photos are never uploaded automatically.

## Permissions
- **Camera**: Used only to preview and capture photos when you use the Camera screen.
- **Location (Approximate / Precise)**: Used only while the app is open to attach GPS coordinates to photos. Background location is not requested. You can disable GPS in Settings or deny permission and still use the camera.

## Network Requests (Optional)
- **Reverse Geocoding & Mini Map**: When enabled in Settings, coordinates may be sent to Android Geocoder or OpenStreetMap (`nominatim.openstreetmap.org` / map tile servers) to resolve street addresses and render map tiles. You can disable this toggle in Settings for strict offline use.
- **Network Time Check**: When enabled in Settings, Marktive sends an HTTPS HEAD request to check the `Date` header for clock offset estimation. No personal or photo data is transmitted.
