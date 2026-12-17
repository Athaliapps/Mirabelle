import ComposeApp
import Foundation
import os

final class NativeVideo: NSObject, IosVideo {
    private let draft: VideoDraft?
    private let failure: VideoFailure?
    private let job = OSAllocatedUnfairLock(initialState: Task<Void, Never>?.none)
    private let closed = OSAllocatedUnfairLock(initialState: false)

    init(draft: VideoDraft) {
        self.draft = draft
        failure = nil
    }

    init(failure: VideoFailure) {
        draft = nil
        self.failure = failure
    }

    static func pick(from provider: NSItemProvider) async -> NativeVideo {
        do {
            let inbox = try ShareInbox.picker()
            try inbox.removeExpired()
            let draft = try inbox.newDraft()
            do {
                try await draft.loadMovie(from: provider)
                return NativeVideo(draft: draft)
            } catch {
                draft.discard()
                throw error
            }
        } catch {
            return NativeVideo(failure: error as? VideoFailure ?? .unavailable)
        }
    }

    func analyze(progress: @escaping (KotlinFloat) -> Void,
                 completion: @escaping (IosVideoResult?, String?) -> Void) {
        guard let draft else {
            completion(nil, (failure ?? .unavailable).rawValue)
            return
        }
        let model = Bundle.main.url(forResource: "ggml-base-q5_1", withExtension: "bin")
        let analyzer = VideoAnalyzer(model: model) { value in
            DispatchQueue.main.async { progress(KotlinFloat(float: value)) }
        }
        job.withLock { task in
            guard !closed.withLock({ $0 }) else { return }
            task = Task.detached(priority: .userInitiated) {
                defer { draft.discard() }
                do {
                    let (seconds, segments) = try await analyzer.analyze(draft)
                    try Task.checkCancellation()
                    DispatchQueue.main.async {
                        let result = IosVideoResult(seconds: seconds)
                        for segment in segments {
                            result.add(text: segment.text, offsetMs: segment.offsetMs, kind: segment.kind)
                        }
                        completion(result, nil)
                    }
                } catch {
                    let failure = error as? VideoFailure ?? .processing
                    DispatchQueue.main.async { completion(nil, failure.rawValue) }
                }
            }
        }
    }

    func close() {
        closed.withLock { $0 = true }
        if let task = job.withLock({ $0 }) {
            task.cancel()
        } else if let draft {
            DispatchQueue.global(qos: .utility).async { draft.discard() }
        }
    }
}

extension MovieWriter: IosVideoDownload {
    func append(data: Data) -> String? {
        do {
            try write(data)
            return nil
        } catch {
            return (error as? VideoFailure ?? .processing).rawValue
        }
    }

    func finishVideo() -> IosVideo? {
        guard let draft = try? finish() else { return nil }
        return NativeVideo(draft: draft)
    }
}
