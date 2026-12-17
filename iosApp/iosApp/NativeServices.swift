import AuthenticationServices
import AVFoundation
import ComposeApp
import CryptoKit
import PhotosUI
import Security
import UniformTypeIdentifiers
import UIKit
import ImageIO

// The host retains native sessions/delegates. Shared Kotlin owns all OAuth state and tokens.
final class NativeServices: NSObject, IosNativeServices,
    ASWebAuthenticationPresentationContextProviding, PHPickerViewControllerDelegate,
    UIImagePickerControllerDelegate, UINavigationControllerDelegate, UIDocumentPickerDelegate {
    private var authSession: ASWebAuthenticationSession?
    private var imageCompletion: (([KotlinByteArray]?, String?) -> Void)?
    private static let defaultPhotoEdge = 2560
    private var videoCompletion: ((IosVideo?) -> Void)?
    private var imageSelectionLimit = 1
    private var imageMaxEdge = NativeServices.defaultPhotoEdge
    private var importCompletion: ((String?, KotlinByteArray?, String?) -> Void)?
    private var exportCompletion: ((String?) -> Void)?
    private var exportDirectory: URL?
    private let exportPrefix = "MirabelleExport-" + UUID().uuidString
    override init() {
        super.init()
        let currentPrefix = exportPrefix
        DispatchQueue.global(qos: .utility).async {
            let temporary = FileManager.default.temporaryDirectory
            let entries = (try? FileManager.default.contentsOfDirectory(at: temporary, includingPropertiesForKeys: nil)) ?? []
            for url in entries where url.lastPathComponent.hasPrefix("MirabelleExport-") && !url.lastPathComponent.hasPrefix(currentPrefix) {
                try? FileManager.default.removeItem(at: url)
            }
        }
    }
    private let maxArchiveBytes = 100 * 1024 * 1024
    private let maxPhotoBytes = 12 * 1024 * 1024

    private var window: UIWindow? {
        UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
            .filter { $0.activationState == .foregroundActive }
            .flatMap(\.windows).first { $0.isKeyWindow }
    }
    private var presenter: UIViewController? {
        var controller = window?.rootViewController
        while let presented = controller?.presentedViewController { controller = presented }
        return controller
    }
    private var canPresent: Bool {
        imageCompletion == nil && videoCompletion == nil && importCompletion == nil && exportCompletion == nil && authSession == nil
    }

    func randomToken() -> String {
        var bytes = [UInt8](repeating: 0, count: 32)
        precondition(SecRandomCopyBytes(kSecRandomDefault, bytes.count, &bytes) == errSecSuccess,
                     "Secure random source unavailable")
        return Data(bytes).base64URL
    }
    func sha256Base64Url(value: String) -> String { Data(SHA256.hash(data: Data(value.utf8))).base64URL }

    func authorize(url: String, completion: @escaping (String?, String?) -> Void) {
        guard canPresent, let target = URL(string: url), window != nil,
              let callback = Bundle.main.object(forInfoDictionaryKey: "MirabelleOAuthRedirectUri") as? String,
              let scheme = URL(string: callback)?.scheme else {
            completion(nil, "unavailable"); return
        }
        let session = ASWebAuthenticationSession(url: target, callbackURLScheme: scheme) { [weak self] url, error in
            DispatchQueue.main.async {
                self?.authSession = nil
                let cancelled = (error as? ASWebAuthenticationSessionError)?.code == .canceledLogin
                completion(url?.absoluteString, cancelled ? "cancelled" : (error == nil ? nil : "browser_failed"))
            }
        }
        session.presentationContextProvider = self
        session.prefersEphemeralWebBrowserSession = true
        authSession = session
        if !session.start() { authSession = nil; completion(nil, "browser_failed") }
    }
    func presentationAnchor(for session: ASWebAuthenticationSession) -> ASPresentationAnchor {
        // authorize checks that a foreground anchor exists before starting the session.
        return window ?? ASPresentationAnchor()
    }

    func pickImage(camera: Bool, maxEdge: Int32, completion: @escaping (KotlinByteArray?, String?) -> Void) {
        let edge = maxEdge > 0 ? Int(maxEdge) : Self.defaultPhotoEdge
        pickImages(camera: camera, maxImages: 1, maxEdge: edge) { photos, error in
            completion(photos?.first, error)
        }
    }
    func pickImages(camera: Bool, maxImages: Int32, completion: @escaping ([KotlinByteArray]?, String?) -> Void) {
        pickImages(camera: camera, maxImages: maxImages, maxEdge: Self.defaultPhotoEdge, completion: completion)
    }
    private func pickImages(camera: Bool, maxImages: Int32, maxEdge: Int, completion: @escaping ([KotlinByteArray]?, String?) -> Void) {
        guard canPresent, presenter != nil else { completion(nil, "unavailable"); return }
        guard (1...6).contains(maxImages) else { completion(nil, "count"); return }
        imageSelectionLimit = Int(maxImages)
        imageMaxEdge = maxEdge
        imageCompletion = completion
        if camera {
            guard UIImagePickerController.isSourceTypeAvailable(.camera) else {
                finishImage(nil, error: "unavailable"); return
            }
            switch AVCaptureDevice.authorizationStatus(for: .video) {
            case .authorized: presentCamera()
            case .notDetermined:
                AVCaptureDevice.requestAccess(for: .video) { [weak self] allowed in
                    DispatchQueue.main.async {
                        if allowed { self?.presentCamera() } else { self?.finishImage(nil, error: "permission") }
                    }
                }
            default: finishImage(nil, error: "permission")
            }
        } else {
            var configuration = PHPickerConfiguration()
            configuration.filter = .images
            configuration.selectionLimit = imageSelectionLimit
            configuration.selection = .ordered
            let picker = PHPickerViewController(configuration: configuration)
            picker.delegate = self
            presenter?.present(picker, animated: true)
        }
    }
    func beginVideoDownload() -> IosVideoDownload? {
        try? MovieWriter(inbox: ShareInbox.picker())
    }

    func pickVideo(completion: @escaping (IosVideo?) -> Void) {
        guard canPresent, let root = presenter else { completion(NativeVideo(failure: .unavailable)); return }
        videoCompletion = completion
        var configuration = PHPickerConfiguration()
        configuration.filter = .videos
        configuration.selectionLimit = 1
        configuration.preferredAssetRepresentationMode = .current
        let picker = PHPickerViewController(configuration: configuration)
        picker.delegate = self
        root.present(picker, animated: true)
    }

    private func presentCamera() {
        guard let root = presenter else { finishImage(nil, error: "unavailable"); return }
        let picker = UIImagePickerController()
        picker.sourceType = .camera
        picker.delegate = self
        root.present(picker, animated: true)
    }
    func picker(_ picker: PHPickerViewController, didFinishPicking results: [PHPickerResult]) {
        picker.dismiss(animated: true)
        if let completion = videoCompletion {
            guard let provider = results.first?.itemProvider else {
                videoCompletion = nil
                completion(nil)
                return
            }
            Task { @MainActor in
                let video = await NativeVideo.pick(from: provider)
                videoCompletion = nil
                completion(video)
            }
            return
        }
        guard results.count <= imageSelectionLimit else { finishImages(nil, error: "count"); return }
        guard !results.isEmpty else { finishImages([]); return }
        loadPhotos(results, index: 0, photos: [], totalBytes: 0)
    }
    private func loadPhotos(_ results: [PHPickerResult], index: Int, photos: [KotlinByteArray], totalBytes: Int) {
        guard index < results.count else { finishImages(photos); return }
        let maxEdge = imageMaxEdge
        results[index].itemProvider.loadFileRepresentation(forTypeIdentifier: UTType.image.identifier) { [weak self] url, error in
            guard let self else { return }
            let data = url.flatMap { self.normalizedPhoto(url: $0, maxEdge: maxEdge) }
            DispatchQueue.main.async {
                guard let data else { self.finishImages(nil, error: "read"); return }
                let total = totalBytes + data.count
                guard total <= 24 * 1024 * 1024 else { self.finishImages(nil, error: "size"); return }
                self.loadPhotos(results, index: index + 1, photos: photos + [data.kotlinBytes], totalBytes: total)
            }
        }
    }
    func imagePickerController(_ picker: UIImagePickerController,
                               didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]) {
        let image = info[.originalImage] as? UIImage
        let maxEdge = imageMaxEdge
        picker.dismiss(animated: true)
        DispatchQueue.global(qos: .userInitiated).async { [weak self] in
            // Camera input is already decoded by UIKit. Redraw to normalize orientation and bound output.
            let bytes = image.flatMap { self?.normalizedPhoto(image: $0, maxEdge: maxEdge) }?.kotlinBytes
            DispatchQueue.main.async { self?.finishImage(bytes, error: bytes == nil ? "read" : nil) }
        }
    }
    func imagePickerControllerDidCancel(_ picker: UIImagePickerController) {
        picker.dismiss(animated: true) { self.finishImage(nil) }
    }
    private func normalizedPhoto(url: URL, maxEdge: Int) -> Data? {
        guard let source = CGImageSourceCreateWithURL(url as CFURL, nil),
              let thumb = CGImageSourceCreateThumbnailAtIndex(source, 0, [
                kCGImageSourceCreateThumbnailFromImageAlways: true,
                kCGImageSourceCreateThumbnailWithTransform: true,
                kCGImageSourceThumbnailMaxPixelSize: maxEdge,
                kCGImageSourceShouldCacheImmediately: true
              ] as CFDictionary) else { return nil }
        return normalizedPhoto(image: UIImage(cgImage: thumb), maxEdge: maxEdge)
    }
    private func normalizedPhoto(image: UIImage, maxEdge: Int) -> Data? {
        let edge = max(image.size.width, image.size.height)
        guard edge > 0 else { return nil }
        let ratio = min(1, CGFloat(maxEdge) / edge)
        let size = CGSize(
            width: max(1, (image.size.width * ratio).rounded()),
            height: max(1, (image.size.height * ratio).rounded())
        )
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        format.opaque = true
        let normalized = UIGraphicsImageRenderer(size: size, format: format).image { context in
            UIColor.white.setFill(); context.fill(CGRect(origin: .zero, size: size))
            image.draw(in: CGRect(origin: .zero, size: size))
        }
        guard let data = normalized.jpegData(compressionQuality: 0.86), data.count <= maxPhotoBytes else { return nil }
        return data
    }
    private func finishImage(_ bytes: KotlinByteArray?, error: String? = nil) {
        finishImages(bytes.map { [$0] }, error: error)
    }
    private func finishImages(_ bytes: [KotlinByteArray]?, error: String? = nil) {
        let completion = imageCompletion
        imageCompletion = nil
        completion?(bytes, error)
        if error != nil {
            let message = error == "permission"
                ? NSLocalizedString("Allow camera access in iPhone Settings to take a photo.", comment: "Camera permission")
                : NSLocalizedString("The photo could not be opened. Try another photo or select it again.", comment: "Photo read error")
            showError(message)
        }
    }

    func importArchive(completion: @escaping (String?, KotlinByteArray?, String?) -> Void) {
        guard canPresent, let root = presenter else { completion(nil, nil, "unavailable"); return }
        importCompletion = completion
        let picker = UIDocumentPickerViewController(forOpeningContentTypes: [.zip], asCopy: false)
        picker.allowsMultipleSelection = false
        picker.delegate = self
        root.present(picker, animated: true)
    }
    func exportArchive(name: String, bytes: KotlinByteArray, completion: @escaping (String?) -> Void) {
        guard canPresent, presenter != nil else { completion("unavailable"); return }
        exportCompletion = completion
        // Copy off main before writing, and keep the file until the system picker completes/cancels.
        DispatchQueue.global(qos: .userInitiated).async { [weak self] in
            guard let self else { return }
            do {
                let directory = FileManager.default.temporaryDirectory.appendingPathComponent(self.exportPrefix + "-" + UUID().uuidString)
                try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
                let safeName = URL(fileURLWithPath: name).lastPathComponent
                let url = directory.appendingPathComponent(safeName.isEmpty ? "mirabelle-archive.zip" : safeName)
                do { try bytes.swiftData.write(to: url, options: [.atomic, .completeFileProtection]) }
                catch { try? FileManager.default.removeItem(at: directory); throw error }
                DispatchQueue.main.async {
                    self.exportDirectory = directory
                    guard let root = self.presenter else { self.finishExport("unavailable"); return }
                    let picker = UIDocumentPickerViewController(forExporting: [url], asCopy: true)
                    picker.delegate = self
                    root.present(picker, animated: true)
                }
            } catch { DispatchQueue.main.async { self.finishExport("write") } }
        }
    }
    func documentPickerWasCancelled(_ controller: UIDocumentPickerViewController) {
        if let completion = importCompletion { importCompletion = nil; completion(nil, nil, nil) }
        else { finishExport(nil) }
    }
    func documentPicker(_ controller: UIDocumentPickerViewController, didPickDocumentsAt urls: [URL]) {
        guard let completion = importCompletion else { finishExport(nil); return }
        guard let url = urls.first else { importCompletion = nil; completion(nil, nil, nil); return }
        DispatchQueue.global(qos: .userInitiated).async { [weak self] in
            guard let self else { return }
            let access = url.startAccessingSecurityScopedResource()
            defer { if access { url.stopAccessingSecurityScopedResource() } }
            var readError: String?
            var data: Data?
            var coordinationError: NSError?
            NSFileCoordinator().coordinate(readingItemAt: url, options: [], error: &coordinationError) { readable in
                do {
                    let handle = try FileHandle(forReadingFrom: readable)
                    defer { try? handle.close() }
                    var result = Data()
                    while let chunk = try handle.read(upToCount: 64 * 1024), !chunk.isEmpty {
                        guard result.count + chunk.count <= self.maxArchiveBytes else { readError = "too_large"; return }
                        result.append(chunk)
                    }
                    // Full archive/schema/media validation is performed by the existing server restore contract.
                    guard result.starts(with: [0x50, 0x4b, 0x03, 0x04]) else { readError = "read"; return }
                    data = result
                } catch { readError = "read" }
            }
            let bytes = data?.kotlinBytes
            DispatchQueue.main.async {
                self.importCompletion = nil
                completion(url.lastPathComponent, bytes,
                               coordinationError == nil ? readError : "read")
            }
        }
    }
    private func finishExport(_ error: String?) {
        if let directory = exportDirectory { try? FileManager.default.removeItem(at: directory) }
        exportDirectory = nil
        let completion = exportCompletion
        exportCompletion = nil
        completion?(error)
    }
    private func showError(_ message: String, attempt: Int = 0) {
        // Permission alerts temporarily deactivate the scene; wait for its presentation anchor.
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.25) { [weak self] in
            guard let self else { return }
            guard let root = self.presenter, root.viewIfLoaded?.window != nil,
                  !root.isBeingPresented, !root.isBeingDismissed else {
                if attempt < 20 { self.showError(message, attempt: attempt + 1) }
                return
            }
            let alert = UIAlertController(title: NSLocalizedString("Photo unavailable", comment: "Photo error"),
                                          message: message, preferredStyle: .alert)
            alert.addAction(UIAlertAction(title: NSLocalizedString("OK", comment: "Dismiss"), style: .default))
            root.present(alert, animated: true)
        }
    }

}

private extension Data {
    var base64URL: String { base64EncodedString().replacingOccurrences(of: "+", with: "-")
        .replacingOccurrences(of: "/", with: "_").replacingOccurrences(of: "=", with: "") }
    var kotlinBytes: KotlinByteArray {
        let result = KotlinByteArray(size: Int32(count))
        for (index, byte) in enumerated() { result.set(index: Int32(index), value: Int8(bitPattern: byte)) }
        return result
    }
}
private extension KotlinByteArray {
    var swiftData: Data {
        var bytes = [UInt8](repeating: 0, count: Int(size))
        for index in bytes.indices { bytes[index] = UInt8(bitPattern: get(index: Int32(index))) }
        return Data(bytes)
    }
}
