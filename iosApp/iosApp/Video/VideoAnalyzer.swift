import AVFoundation
import Vision

struct VideoSegment {
    let text: String
    let offsetMs: Int64
    let kind: String
}

struct VideoEvidence {
    private(set) var segments = [VideoSegment]()
    private var remaining = 100_000

    mutating func append(_ text: String, at offsetMs: Int64, kind: String) throws {
        let cleaned = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleaned.isEmpty else { return }
        guard segments.count < 2000, cleaned.utf16.count <= remaining else { throw VideoFailure.tooLarge }
        remaining -= cleaned.utf16.count
        segments.append(VideoSegment(text: cleaned, offsetMs: max(0, offsetMs), kind: kind))
    }
}

struct VideoAnalyzer {
    let model: URL?
    let progress: (Float) -> Void

    func analyze(_ draft: VideoDraft) async throws -> (Double, [VideoSegment]) {
        let (asset, seconds) = try await draft.openMovie()
        try Task.checkCancellation()
        var evidence = VideoEvidence()
        if let track = try await asset.loadTracks(withMediaType: .audio).first {
            guard let model else { throw VideoFailure.processing }
            try await SpeechDecoder(model: model).transcribe(
                asset: asset, track: track, seconds: seconds, evidence: &evidence,
                progress: { progress($0 * 0.8) }
            )
        }
        try Task.checkCancellation()
        try await recognizeText(asset: asset, seconds: seconds, evidence: &evidence)
        try Task.checkCancellation()
        return (seconds, evidence.segments.sorted { $0.offsetMs < $1.offsetMs })
    }

    private func recognizeText(asset: AVAsset, seconds: Double, evidence: inout VideoEvidence) async throws {
        let generator = AVAssetImageGenerator(asset: asset)
        generator.appliesPreferredTrackTransform = true
        generator.maximumSize = CGSize(width: 1280, height: 1280)
        let frames = min(12, Int(ceil(seconds)))
        var seen = Set<String>()
        for index in 0..<frames {
            try Task.checkCancellation()
            let sample = seconds * (Double(index) + 0.5) / Double(frames)
            let time = CMTime(seconds: sample, preferredTimescale: 600)
            defer { progress(0.8 + 0.2 * Float(index + 1) / Float(frames)) }
            guard let frame = try? await generator.image(at: time) else { continue }
            try Task.checkCancellation()
            let lines = autoreleasepool { Self.readText(frame.image) }
            let timestamp = frame.actualTime.seconds.isFinite ? frame.actualTime.seconds : sample
            for line in lines where seen.insert(line).inserted {
                try evidence.append(line, at: Int64(min(seconds, max(0, timestamp)) * 1000), kind: "visual")
            }
        }
    }

    private static func readText(_ image: CGImage) -> [String] {
        let request = VNRecognizeTextRequest()
        request.recognitionLevel = .accurate
        request.recognitionLanguages = ["fr-FR", "en-US"]
        let handler = VNImageRequestHandler(cgImage: image, options: [:])
        do { try handler.perform([request]) } catch { return [] }
        return request.results?.compactMap { $0.topCandidates(1).first?.string } ?? []
    }
}
