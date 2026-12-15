import Foundation
import UniformTypeIdentifiers

enum ShareRequest {
    static func stage(_ items: [NSExtensionItem], in destination: ShareInbox? = nil) async throws {
        let inbox = try destination ?? ShareInbox.shared()
        try inbox.removeExpired()
        let draft = try inbox.newDraft()
        defer { draft.discard() }
        var parts = [String]()
        for item in items {
            try Task.checkCancellation()
            if let text = item.attributedContentText?.string { parts.append(text) }
            for provider in item.attachments ?? [] {
                if provider.hasItemConformingToTypeIdentifier(UTType.movie.identifier) {
                    try await draft.loadMovie(from: provider)
                }
                if provider.hasItemConformingToTypeIdentifier(UTType.url.identifier),
                   let url = try? await provider.loadItem(forTypeIdentifier: UTType.url.identifier) as? URL,
                   let scheme = url.scheme?.lowercased(), ["https", "http"].contains(scheme) {
                    parts.append(url.absoluteString)
                }
                if let text = await caption(from: provider) { parts.append(text) }
            }
        }
        if draft.hasMovie { _ = try await draft.openMovie() }
        try Task.checkCancellation()
        var seen = Set<String>()
        let text = parts.map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty && seen.insert($0).inserted }
            .joined(separator: "\n")
        try draft.publish(text: text)
    }

    private static func caption(from provider: NSItemProvider) async -> String? {
        let type = provider.hasItemConformingToTypeIdentifier(UTType.plainText.identifier)
            ? UTType.plainText : UTType.text
        guard provider.hasItemConformingToTypeIdentifier(type.identifier),
              let value = try? await provider.loadItem(forTypeIdentifier: type.identifier) else { return nil }
        if let text = value as? String { return text }
        if let text = value as? NSAttributedString { return text.string }
        if let data = value as? Data { return String(data: data, encoding: .utf8) }
        return nil
    }
}
