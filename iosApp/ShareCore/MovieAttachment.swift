import AVFoundation
import UniformTypeIdentifiers

extension VideoDraft {
    func loadMovie(from provider: NSItemProvider) async throws {
        guard !hasMovie else { throw VideoFailure.unavailable }
        let loading = Progress(totalUnitCount: 1)
        try await withTaskCancellationHandler {
            try await withCheckedThrowingContinuation { (continuation: CheckedContinuation<Void, Error>) in
                let request = provider.loadFileRepresentation(forTypeIdentifier: UTType.movie.identifier) { url, _ in
                    do {
                        guard let url else { throw VideoFailure.unavailable }
                        // The provider removes the source when this callback returns.
                        try copyMovie(from: url, loading: loading)
                        continuation.resume()
                    } catch {
                        continuation.resume(throwing: error)
                    }
                }
                loading.addChild(request, withPendingUnitCount: 1)
            }
        } onCancel: { loading.cancel() }
        try Task.checkCancellation()
    }

    func openMovie() async throws -> (asset: AVURLAsset, seconds: Double) {
        try Task.checkCancellation()
        let asset = AVURLAsset(url: movie, options: [
            AVURLAssetReferenceRestrictionsKey: AVAssetReferenceRestrictions.forbidAll.rawValue
        ])
        guard let seconds = try? await asset.load(.duration).seconds else {
            try Task.checkCancellation()
            throw VideoFailure.durationUnknown
        }
        try VideoLimits.checkDuration(seconds)
        guard try await !asset.loadTracks(withMediaType: .video).isEmpty else {
            throw VideoFailure.unavailable
        }
        return (asset, seconds)
    }
}
