import CoreTransferable
import Foundation
import ImageIO
import PhotosUI
import Shared
import SwiftUI
import UIKit
import UniformTypeIdentifiers

private enum ReceiptImageError: Error {
    case invalid
}

struct ReceiptPhotoTransfer: Transferable {
    let data: Data

    static var transferRepresentation: some TransferRepresentation {
        FileRepresentation(importedContentType: .image) { received in
            let size = try received.file.resourceValues(forKeys: [.fileSizeKey]).fileSize ?? 0
            let limit = Int(ReceiptPhotoStorageKt.MAX_RECEIPT_PHOTO_BYTES)
            guard size > 0, size <= limit else { throw ReceiptImageError.invalid }
            let data = try Data(contentsOf: received.file)
            guard data.count <= limit, receiptThumbnail(data) != nil else { throw ReceiptImageError.invalid }
            return ReceiptPhotoTransfer(data: data)
        }
    }
}

func loadReceiptImage(_ item: PhotosPickerItem) async throws -> Data {
    if let file = try? await item.loadTransferable(type: ReceiptPhotoTransfer.self) {
        return file.data
    }
    try Task.checkCancellation()
    guard let data = try await item.loadTransferable(type: Data.self),
          !data.isEmpty,
          data.count <= Int(ReceiptPhotoStorageKt.MAX_RECEIPT_PHOTO_BYTES),
          receiptThumbnail(data) != nil else {
        throw ReceiptImageError.invalid
    }
    return data
}

func receiptThumbnail(_ data: Data, maxSize: Int = 1_600) -> UIImage? {
    guard let source = CGImageSourceCreateWithData(data as CFData, nil) else { return nil }
    let options: [CFString: Any] = [
        kCGImageSourceCreateThumbnailFromImageAlways: true,
        kCGImageSourceCreateThumbnailWithTransform: true,
        kCGImageSourceThumbnailMaxPixelSize: maxSize
    ]
    return CGImageSourceCreateThumbnailAtIndex(source, 0, options as CFDictionary).map { UIImage(cgImage: $0) }
}
