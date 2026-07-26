package com.mirabelle.app.images

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSUUID
import platform.UIKit.UIApplication
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerEditedImage
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIViewController
import platform.darwin.NSObject
import platform.posix.memcpy

@Composable
actual fun rememberImagePickerLauncher(onImagePicked: (PickedImage) -> Unit): ImagePickerLauncher =
    remember(onImagePicked) { IosImagePickerLauncher(onImagePicked) }

private class IosImagePickerLauncher(private val onImagePicked: (PickedImage) -> Unit) :
    ImagePickerLauncher {
    private var delegate: PickerDelegate? = null

    override fun pickFromLibrary() {
        present(UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypePhotoLibrary)
    }

    override fun takePhoto() {
        val sourceType =
            if (
                UIImagePickerController.isSourceTypeAvailable(
                    UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
                )
            ) {
                UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
            } else {
                UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypePhotoLibrary
            }
        present(sourceType)
    }

    private fun present(sourceType: UIImagePickerControllerSourceType) {
        val root = UIApplication.sharedApplication.keyWindow?.rootViewController?.topMost()
        root ?: return

        val picker = UIImagePickerController()
        val pickerDelegate = PickerDelegate(onPicked = onImagePicked, onDone = { delegate = null })
        delegate = pickerDelegate
        picker.sourceType = sourceType
        picker.delegate = pickerDelegate
        root.presentViewController(picker, animated = true, completion = null)
    }
}

private class PickerDelegate(
    private val onPicked: (PickedImage) -> Unit,
    private val onDone: () -> Unit,
) : NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {
    override fun imagePickerController(
        picker: UIImagePickerController,
        didFinishPickingMediaWithInfo: Map<Any?, *>,
    ) {
        val image =
            didFinishPickingMediaWithInfo[UIImagePickerControllerEditedImage] as? UIImage
                ?: didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
        val bytes = image?.jpegBytes()
        if (bytes != null) {
            onPicked(
                PickedImage(
                    uploadKey = NSUUID.UUID().UUIDString,
                    fileName = "ios-photo.jpg",
                    contentType = "image/jpeg",
                    bytes = bytes,
                )
            )
        }
        picker.dismissViewControllerAnimated(true, completion = onDone)
    }

    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
        picker.dismissViewControllerAnimated(true, completion = onDone)
    }
}

private fun UIViewController.topMost(): UIViewController {
    val presented = presentedViewController
    return if (presented != null) presented.topMost() else this
}

@OptIn(ExperimentalForeignApi::class)
private fun UIImage.jpegBytes(): ByteArray? {
    val data = UIImageJPEGRepresentation(this, 0.92) ?: return null
    return data.toByteArray()
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val result = ByteArray(length.toInt())
    result.usePinned { pinned -> memcpy(pinned.addressOf(0), bytes, length) }
    return result
}
