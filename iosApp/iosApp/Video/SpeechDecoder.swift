import AVFoundation
import os

final class SpeechDecoder {
    private let context: OpaquePointer
    private let cancelled = OSAllocatedUnfairLock(initialState: false)
    private let sampleRate = 16_000

    init(model: URL) throws {
        var params = whisper_context_default_params()
        params.use_gpu = false
        guard let context = whisper_init_from_file_with_params(model.path, params) else {
            throw VideoFailure.processing
        }
        self.context = context
    }

    deinit { whisper_free(context) }

    func transcribe(asset: AVAsset, track: AVAssetTrack, seconds: Double,
                    evidence: inout VideoEvidence, progress: (Float) -> Void) async throws {
        let reader = try AVAssetReader(asset: asset)
        let output = AVAssetReaderTrackOutput(track: track, outputSettings: [
            AVFormatIDKey: kAudioFormatLinearPCM,
            AVSampleRateKey: sampleRate,
            AVNumberOfChannelsKey: 1,
            AVLinearPCMBitDepthKey: 32,
            AVLinearPCMIsFloatKey: true,
            AVLinearPCMIsBigEndianKey: false,
            AVLinearPCMIsNonInterleaved: false
        ])
        guard reader.canAdd(output) else { throw VideoFailure.processing }
        reader.add(output)
        guard reader.startReading() else { throw VideoFailure.processing }
        defer { reader.cancelReading() }
        try await withTaskCancellationHandler {
            var samples = [Float]()
            var total = 0
            var start = 0.0
            let window = 30 * sampleRate
            while let buffer = output.copyNextSampleBuffer() {
                try Task.checkCancellation()
                if samples.isEmpty { start = buffer.presentationTimeStamp.seconds }
                guard start.isFinite, start <= seconds else { throw VideoFailure.processing }
                let floats = try decodeSamples(buffer)
                total += floats.count
                guard total <= VideoLimits.maxSeconds * sampleRate else { throw VideoFailure.tooLong }
                samples.append(contentsOf: floats)
                while samples.count >= window {
                    try transcribe(Array(samples.prefix(window)), start: start, seconds: seconds, evidence: &evidence)
                    samples.removeFirst(window)
                    start += 30
                    progress(min(1, Float(total) / Float(seconds * Double(sampleRate))))
                }
            }
            guard reader.status == .completed else { throw VideoFailure.processing }
            if !samples.isEmpty {
                try transcribe(samples, start: start, seconds: seconds, evidence: &evidence)
            }
        } onCancel: {
            self.cancelled.withLock { $0 = true }
        }
    }

    private func decodeSamples(_ buffer: CMSampleBuffer) throws -> [Float] {
        guard let block = buffer.dataBuffer else { throw VideoFailure.processing }
        let length = CMBlockBufferGetDataLength(block)
        guard length > 0, length % 4 == 0, length <= sampleRate * 4 * 30 else {
            throw VideoFailure.processing
        }
        var result = [Float](repeating: 0, count: length / 4)
        let status = result.withUnsafeMutableBytes {
            CMBlockBufferCopyDataBytes(block, atOffset: 0, dataLength: length, destination: $0.baseAddress!)
        }
        guard status == noErr else { throw VideoFailure.processing }
        return result
    }

    private func transcribe(_ samples: [Float], start: Double, seconds: Double,
                            evidence: inout VideoEvidence) throws {
        try Task.checkCancellation()
        guard samples.contains(where: { abs($0) > 0.001 }) else { return }
        var params = whisper_full_default_params(WHISPER_SAMPLING_BEAM_SEARCH)
        params.beam_search.beam_size = 3
        params.no_context = true
        params.language = nil
        params.n_threads = 3
        params.print_progress = false
        params.print_realtime = false
        params.print_timestamps = false
        params.suppress_nst = true
        params.abort_callback_user_data = Unmanaged.passUnretained(self).toOpaque()
        params.abort_callback = { opaque in
            guard let opaque else { return true }
            let decoder = Unmanaged<SpeechDecoder>.fromOpaque(opaque).takeUnretainedValue()
            return decoder.cancelled.withLock { $0 }
        }
        let result = whisper_full(context, params, samples, Int32(samples.count))
        try Task.checkCancellation()
        guard result == 0 else { throw VideoFailure.processing }
        for index in 0..<whisper_full_n_segments(context) {
            guard whisper_full_get_segment_no_speech_prob(context, index) <= params.no_speech_thold else { continue }
            guard let text = whisper_full_get_segment_text(context, index) else { continue }
            let offset = Int64(max(0, start) * 1000) + whisper_full_get_segment_t0(context, index) * 10
            if offset <= Int64(seconds * 1000) {
                try evidence.append(String(cString: text), at: offset, kind: "speech")
            }
        }
    }
}
