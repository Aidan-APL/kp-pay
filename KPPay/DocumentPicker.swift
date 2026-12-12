import SwiftUI
import UIKit
import UniformTypeIdentifiers

/// Apple's Files picker, wrapped for SwiftUI. More reliable than
/// SwiftUI's fileImporter when choosing a folder.
struct DocumentPicker: UIViewControllerRepresentable {
    enum Kind {
        case folder
        case backupFile
        case export(URL)
    }

    let kind: Kind
    let onPick: (URL) -> Void
    let onDone: () -> Void

    func makeCoordinator() -> Coordinator {
        Coordinator(onPick: onPick, onDone: onDone)
    }

    func makeUIViewController(context: Context) -> UIDocumentPickerViewController {
        let picker: UIDocumentPickerViewController
        switch kind {
        case .folder:
            picker = UIDocumentPickerViewController(forOpeningContentTypes: [.folder])
        case .backupFile:
            // Accept any file: iCloud doesn't always label .json files as JSON,
            // which greys them out. KP Pay checks the file itself after picking.
            // asCopy makes iOS download the file and hand over a local copy.
            picker = UIDocumentPickerViewController(forOpeningContentTypes: [.item], asCopy: true)
        case .export(let url):
            picker = UIDocumentPickerViewController(forExporting: [url], asCopy: true)
        }
        picker.allowsMultipleSelection = false
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ uiViewController: UIDocumentPickerViewController, context: Context) {}

    final class Coordinator: NSObject, UIDocumentPickerDelegate {
        let onPick: (URL) -> Void
        let onDone: () -> Void

        init(onPick: @escaping (URL) -> Void, onDone: @escaping () -> Void) {
            self.onPick = onPick
            self.onDone = onDone
        }

        func documentPicker(_ controller: UIDocumentPickerViewController, didPickDocumentsAt urls: [URL]) {
            if let url = urls.first {
                onPick(url)
            }
            onDone()
        }

        func documentPickerWasCancelled(_ controller: UIDocumentPickerViewController) {
            onDone()
        }
    }
}
