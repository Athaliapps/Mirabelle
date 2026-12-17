import SwiftUI
import ComposeApp

private final class AppStartup: ObservableObject {
    @Published var ready = false
    private let nativeServices = NativeServices()
    private let inbox = DispatchQueue(label: "Mirabelle.share-inbox", qos: .userInitiated)

    init() { start() }

    func receiveShares() {
        inbox.async {
            try? ShareInbox.picker().removeExpired()
            guard let shares = try? ShareInbox.shared().claimShares() else { return }
            DispatchQueue.main.async {
                for share in shares {
                    IosShares.shared.receive(text: share.text, video: share.draft.map(NativeVideo.init(draft:)))
                }
            }
        }
    }
    func start() {
        do {
            try IosApplication.shared.initialize(services: nativeServices)
            ready = true
        } catch { ready = false }
    }
}

@main
struct iOSApp: App {
    @Environment(\.scenePhase) private var phase
    @StateObject private var startup = AppStartup()
    var body: some Scene {
        WindowGroup {
            Group {
                if startup.ready {
                    ContentView()
                        .onChange(of: phase, initial: true) {
                            if phase == .active { startup.receiveShares() }
                        }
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
