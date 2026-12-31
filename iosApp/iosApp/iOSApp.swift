import GoogleMaps
import Shared
import SwiftUI
import UserNotifications

@main
struct iOSApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate

    init() {
        NativeMaps.shared.mapbox = MapboxMapProvider()
        // Google's needs its key before any map is made, and there is no Google map without one.
        if let key = Bundle.main.object(forInfoDictionaryKey: "GMSApiKey") as? String, !key.isEmpty {
            GMSServices.provideAPIKey(key)
            NativeMaps.shared.google = GoogleMapProvider()
        }
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}

/// Firebase itself is started from the shared Kotlin code.
class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        return true
    }

    /// Show a notification that arrives while the app is open.
    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification
    ) async -> UNNotificationPresentationOptions {
        [.banner, .sound, .list]
    }

    /// A pressed notification carries the job it is about.
    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse
    ) async {
        guard let jobId = response.notification.request.content.userInfo["jobId"] as? String else { return }
        await MainActor.run { NotificationTaps.shared.opened(jobId: jobId) }
    }
}
