import Shared
import SwiftUI

@main
struct iOSApp: App {
    init() {
        IosBootstrap.shared.start()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
