import SwiftUI

@main
struct iOSApp: App {
    init() {
        MainViewControllerKt.initKoinIfNeeded()
        YandexMapBridge.configureIfAvailable()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                .ignoresSafeArea(.all)
        }
    }
}
