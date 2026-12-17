import UIKit

final class ShareViewController: UIViewController {
    private var request: Task<Void, Never>?

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .systemBackground
        let spinner = UIActivityIndicatorView(style: .large)
        spinner.center = view.center
        spinner.autoresizingMask = [.flexibleLeftMargin, .flexibleRightMargin, .flexibleTopMargin, .flexibleBottomMargin]
        view.addSubview(spinner)
        spinner.startAnimating()
    }

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        guard request == nil else { return }
        let items = extensionContext?.inputItems.compactMap { $0 as? NSExtensionItem } ?? []
        request = Task {
            do {
                try await ShareRequest.stage(items)
                finish("Open Mirabelle to continue the import.")
            } catch VideoFailure.tooLarge {
                finish("Limit the video to 100 MB and the text to 100,000 characters.")
            } catch VideoFailure.tooLong {
                finish("Choose a video of 20 minutes or less.")
            } catch {
                if !Task.isCancelled { finish("Share a link, text, or one video.") }
            }
        }
    }

    override func viewDidDisappear(_ animated: Bool) {
        super.viewDidDisappear(animated)
        request?.cancel()
    }

    private func finish(_ message: String) {
        let alert = UIAlertController(title: "Mirabelle", message: NSLocalizedString(message, comment: ""),
                                      preferredStyle: .alert)
        alert.addAction(UIAlertAction(title: "OK", style: .default) { [weak self] _ in
            self?.extensionContext?.completeRequest(returningItems: nil)
        })
        present(alert, animated: true)
    }
}
