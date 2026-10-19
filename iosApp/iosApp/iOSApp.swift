import SwiftUI
import ComposeApp

private final class AppStartup: ObservableObject {
    @Published var ready = false
    private let nativeServices = NativeServices()
    init() { start() }
    func start() {
        do {
            try IosApplication.shared.initialize(services: nativeServices)
            ready = true
        } catch { ready = false }
    }
}

@main
struct iOSApp: App {
    @StateObject private var startup = AppStartup()
    var body: some Scene {
        WindowGroup {
            Group {
                if startup.ready {
                    ContentView()
                        .onOpenURL { IosApplication.shared.receiveCallback(url: $0.absoluteString) }
                } else {
                    ContentUnavailableView {
                        Label("Mirabelle could not start", systemImage: "lock.shield")
                    } description: {
                        Text("Unlock your iPhone and try again. If this continues, contact the person who provided this beta.")
                    } actions: { Button("Try again") { startup.start() } }
                }
            }.preferredColorScheme(.light)
        }
    }
}
