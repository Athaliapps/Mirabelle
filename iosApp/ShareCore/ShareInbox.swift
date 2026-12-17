import Foundation

enum VideoFailure: String, Error {
    case tooLarge = "source_too_large"
    case tooLong = "video_too_long"
    case durationUnknown = "duration_unavailable"
    case unavailable = "video_unavailable"
    case processing = "processing_failed"
}

enum VideoLimits {
    static let maxBytes = 100_000_000
    static let maxSeconds = 1200

    static func checkDuration(_ seconds: Double) throws {
        guard seconds.isFinite, seconds > 0 else { throw VideoFailure.durationUnknown }
        guard seconds <= Double(maxSeconds) else { throw VideoFailure.tooLong }
    }
}

private func protectedDirectory(_ directory: URL) throws {
    try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true,
                                           attributes: [.protectionKey: FileProtectionType.complete])
    var folder = directory
    var attributes = URLResourceValues()
    attributes.isExcludedFromBackup = true
    try folder.setResourceValues(attributes)
}

struct VideoDraft {
    let directory: URL
    var movie: URL { directory.appendingPathComponent("clip.mov") }
    var hasMovie: Bool { FileManager.default.fileExists(atPath: movie.path) }
    fileprivate var caption: URL { directory.appendingPathComponent("caption.txt") }

    func copyMovie(from source: URL, loading: Progress? = nil) throws {
        guard source.isFileURL, !hasMovie else { throw VideoFailure.unavailable }
        let input = try FileHandle(forReadingFrom: source)
        defer { try? input.close() }
        guard try input.seekToEnd() <= VideoLimits.maxBytes else { throw VideoFailure.tooLarge }
        try input.seek(toOffset: 0)
        try Data().write(to: movie, options: [.completeFileProtection, .withoutOverwriting])
        do {
            let output = try FileHandle(forWritingTo: movie)
            defer { try? output.close() }
            var size = 0
            while let chunk = try input.read(upToCount: 64 * 1024), !chunk.isEmpty {
                if loading?.isCancelled == true { throw CancellationError() }
                try Task.checkCancellation()
                size += chunk.count
                guard size <= VideoLimits.maxBytes else { throw VideoFailure.tooLarge }
                try output.write(contentsOf: chunk)
            }
            guard size > 0 else { throw VideoFailure.unavailable }
        } catch {
            try? FileManager.default.removeItem(at: movie)
            throw error
        }
    }

    func discard() {
        try? FileManager.default.removeItem(at: directory)
    }

    func publish(text: String) throws {
        guard !text.isEmpty || hasMovie else { throw VideoFailure.unavailable }
        guard text.utf16.count <= 100_000 else { throw VideoFailure.tooLarge }
        try Data(text.utf8).write(to: caption, options: .completeFileProtection)
        let ready = directory.deletingLastPathComponent().appendingPathComponent("ready-" + UUID().uuidString)
        try FileManager.default.moveItem(at: directory, to: ready)
    }
}

struct ShareInbox {
    let root: URL

    init(root: URL) throws {
        self.root = root
        try protectedDirectory(root)
    }

    static func shared() throws -> ShareInbox {
        guard let group = Bundle.main.object(forInfoDictionaryKey: "MirabelleShareGroup") as? String,
              let container = FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: group)
        else { throw VideoFailure.unavailable }
        return try ShareInbox(root: container.appendingPathComponent("IncomingShares"))
    }

    static func picker() throws -> ShareInbox {
        try ShareInbox(root: FileManager.default.temporaryDirectory.appendingPathComponent("MirabelleVideo"))
    }

    func newDraft() throws -> VideoDraft {
        let directory = root.appendingPathComponent("draft-" + UUID().uuidString)
        try protectedDirectory(directory)
        return VideoDraft(directory: directory)
    }

    func removeExpired(now: Date = Date()) throws {
        for entry in try entries() where now.timeIntervalSince(entry.created) > 3600 {
            try? FileManager.default.removeItem(at: entry.url)
        }
    }

    private func entries() throws -> [(url: URL, created: Date)] {
        let urls = try FileManager.default.contentsOfDirectory(at: root, includingPropertiesForKeys: [.creationDateKey])
        return urls.compactMap { url in
            guard ["draft-", "ready-", "claimed-"].contains(where: url.lastPathComponent.hasPrefix),
                  let date = try? url.resourceValues(forKeys: [.creationDateKey]).creationDate else { return nil }
            return (url, date)
        }
    }

    struct Share {
        let text: String
        let draft: VideoDraft?
    }

    func claimShares(now: Date = Date()) throws -> [Share] {
        try removeExpired(now: now)
        let pending = try entries().filter { $0.url.lastPathComponent.hasPrefix("ready-") }
        return pending.sorted { $0.created < $1.created }.compactMap { entry in
            let draft = VideoDraft(directory: root.appendingPathComponent("claimed-" + UUID().uuidString))
            // A rename gives one scene exclusive access to this share.
            do { try FileManager.default.moveItem(at: entry.url, to: draft.directory) }
            catch { return nil }
            guard let text = try? String(contentsOf: draft.caption, encoding: .utf8) else {
                draft.discard()
                return nil
            }
            try? FileManager.default.removeItem(at: draft.caption)
            if draft.hasMovie { return Share(text: text, draft: draft) }
            draft.discard()
            return text.isEmpty ? nil : Share(text: text, draft: nil)
        }
    }
}
