import Foundation
import UniformTypeIdentifiers

@main
struct MediaTests {
    static func main() async throws {
        let model = URL(fileURLWithPath: CommandLine.arguments[1])
        let source = URL(fileURLWithPath: CommandLine.arguments[2])
        let root = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        let inbox = try ShareInbox(root: root)
        defer { try? FileManager.default.removeItem(at: root) }
        let movie = NSItemProvider()
        movie.registerFileRepresentation(forTypeIdentifier: UTType.movie.identifier,
                                         fileOptions: [], visibility: .all) { completion in
            completion(source, false, nil)
            return nil
        }
        let link = URL(string: "https://example.org/cake")!
        let item = NSExtensionItem()
        item.attributedContentText = NSAttributedString(string: "Cake")
        item.attachments = [
            movie,
            NSItemProvider(item: link as NSURL, typeIdentifier: UTType.url.identifier),
            NSItemProvider(item: "2 eggs" as NSString, typeIdentifier: UTType.plainText.identifier)
        ]
        try await ShareRequest.stage([item], in: inbox)
        let shared = try inbox.claimShares()
        precondition(shared.count == 1 && shared[0].text == "Cake\nhttps://example.org/cake\n2 eggs")
        let remaining = try inbox.claimShares()
        precondition(remaining.isEmpty)
        let draft = shared[0].draft!
        defer { draft.discard() }
        let download = try streamedCopy(of: draft.movie, inbox: inbox)
        defer { download.discard() }
        var progress = [Float]()
        let analyzer = VideoAnalyzer(model: model) { progress.append($0) }
        let (duration, segments) = try await analyzer.analyze(download)
        precondition((10...12).contains(duration))
        precondition(segments.contains { $0.kind == "speech" && $0.text.lowercased().contains("country") })
        precondition(segments.contains { $0.kind == "visual" && $0.text.lowercased().contains("sugar") })
        precondition(segments.allSatisfy { (0...Int64(duration * 1000)).contains($0.offsetMs) })
        precondition(progress == progress.sorted() && progress.last == 1)
        let task = Task { try await analyzer.analyze(download) }
        task.cancel()
        do {
            _ = try await task.value
            preconditionFailure("The cancelled import completed.")
        } catch is CancellationError {}
        print("Speech, visual text, timestamps, progress and cancellation passed.")
    }

    private static func streamedCopy(of source: URL, inbox: ShareInbox) throws -> VideoDraft {
        let writer = try MovieWriter(inbox: inbox)
        defer { writer.discard() }
        let input = try FileHandle(forReadingFrom: source)
        defer { try? input.close() }
        while let chunk = try input.read(upToCount: 8192), !chunk.isEmpty {
            try writer.write(chunk)
        }
        return try writer.finish()
    }
}
