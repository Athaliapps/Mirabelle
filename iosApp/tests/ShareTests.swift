import Foundation

@main
struct ShareTests {
    static func main() throws {
        let root = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        let inbox = try ShareInbox(root: root)
        defer { try? FileManager.default.removeItem(at: root) }
        try checkDownload(inbox)
        let source = root.appendingPathComponent("source.mov")
        let bytes = Data("private clip".utf8)
        try bytes.write(to: source)
        let draft = try inbox.newDraft()
        try draft.copyMovie(from: source)
        let whileCopying = try inbox.claimShares()
        precondition(whileCopying.isEmpty)
        let caption = "https://example.org/recipe\n2 eggs"
        try draft.publish(text: caption)
        let shares = try inbox.claimShares()
        precondition(shares.count == 1 && shares[0].text == caption)
        let claimed = shares[0].draft!
        let copied = try Data(contentsOf: claimed.movie)
        precondition(copied == bytes)
        let second = try inbox.claimShares()
        precondition(second.isEmpty)
        claimed.discard()
        precondition(!FileManager.default.fileExists(atPath: claimed.movie.path))
        precondition(FileManager.default.fileExists(atPath: source.path))

        try inbox.newDraft().publish(text: "Recipe")
        let textOnly = try inbox.claimShares()
        precondition(textOnly.count == 1 && textOnly[0].draft == nil)
        let expired = try inbox.newDraft()
        try expired.copyMovie(from: source)
        try expired.publish(text: "")
        let later = try inbox.claimShares(now: Date().addingTimeInterval(3601))
        precondition(later.isEmpty)
        let remaining = try FileManager.default.contentsOfDirectory(atPath: root.path)
        precondition(remaining == ["source.mov"])

        let cancelled = try inbox.newDraft()
        let loading = Progress(totalUnitCount: 1)
        loading.cancel()
        do {
            try cancelled.copyMovie(from: source, loading: loading)
            preconditionFailure("An interrupted copy left data behind")
        } catch is CancellationError {}
        precondition(!cancelled.hasMovie)
        cancelled.discard()

        let tooMuchText = try inbox.newDraft()
        do {
            try tooMuchText.publish(text: String(repeating: "A", count: 100_001))
            preconditionFailure("Accepted an oversized caption")
        } catch VideoFailure.tooLarge {}
        tooMuchText.discard()

        let largeFile = try FileHandle(forWritingTo: source)
        try largeFile.truncate(atOffset: 100_000_001)
        try largeFile.close()
        let oversized = try inbox.newDraft()
        do {
            try oversized.copyMovie(from: source)
            preconditionFailure("Accepted an oversized video")
        } catch VideoFailure.tooLarge {}
        precondition(!FileManager.default.fileExists(atPath: oversized.movie.path))
        oversized.discard()

        for value in [Double.nan, -.infinity, .infinity, 0, -1] {
            do {
                try VideoLimits.checkDuration(value)
                preconditionFailure("Accepted an invalid duration")
            } catch VideoFailure.durationUnknown {}
        }
        try VideoLimits.checkDuration(1200)
        do {
            try VideoLimits.checkDuration(1200.01)
            preconditionFailure("Accepted a long video")
        } catch VideoFailure.tooLong {}
        print("Share handoff, expiration and video limits passed.")
    }

    private static func checkDownload(_ inbox: ShareInbox) throws {
        let cancelled = try MovieWriter(inbox: inbox)
        try cancelled.write(Data([1, 2, 3]))
        cancelled.discard()
        try checkEmpty(inbox)

        let empty = try MovieWriter(inbox: inbox)
        do {
            _ = try empty.finish()
            preconditionFailure("An empty video was accepted")
        } catch VideoFailure.unavailable {}
        empty.discard()
        try checkEmpty(inbox)

        let writer = try MovieWriter(inbox: inbox)
        try writer.write(Data([1, 2]))
        try writer.write(Data([3, 4]))
        let video = try writer.finish()
        writer.discard()
        let bytes = try Data(contentsOf: video.movie)
        precondition(bytes == Data([1, 2, 3, 4]))
        video.discard()
        try checkEmpty(inbox)

        let oversized = try MovieWriter(inbox: inbox)
        let chunk = Data(repeating: 1, count: 1_000_000)
        for _ in 0..<100 { try oversized.write(chunk) }
        do {
            try oversized.write(Data([0]))
            preconditionFailure("Downloaded more than 100 MB")
        } catch VideoFailure.tooLarge {}
        oversized.discard()
        try checkEmpty(inbox)
    }

    private static func checkEmpty(_ inbox: ShareInbox) throws {
        let entries = try FileManager.default.contentsOfDirectory(atPath: inbox.root.path)
        precondition(entries.isEmpty)
    }
}
