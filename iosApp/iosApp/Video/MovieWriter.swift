import Foundation

final class MovieWriter {
    private var draft: VideoDraft?
    private var output: FileHandle?
    private var size = 0

    init(inbox: ShareInbox) throws {
        let draft = try inbox.newDraft()
        do {
            try Data().write(to: draft.movie, options: [.completeFileProtection, .withoutOverwriting])
            output = try FileHandle(forWritingTo: draft.movie)
            self.draft = draft
        } catch {
            draft.discard()
            throw error
        }
    }

    deinit { discard() }

    func write(_ data: Data) throws {
        guard let output else { throw VideoFailure.unavailable }
        guard data.count <= VideoLimits.maxBytes - size else { throw VideoFailure.tooLarge }
        try output.write(contentsOf: data)
        size += data.count
    }

    func finish() throws -> VideoDraft {
        guard let draft, let output, size > 0 else { throw VideoFailure.unavailable }
        try output.close()
        self.output = nil
        self.draft = nil
        return draft
    }

    func discard() {
        try? output?.close()
        output = nil
        draft?.discard()
        draft = nil
    }
}
