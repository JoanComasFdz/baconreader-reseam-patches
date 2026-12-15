// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.patches.baconreader.media

import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.field
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch
import com.joancomasfdz.baconreader.redgifssave.bindings.SaveRedgifsVideos
import com.joancomasfdz.baconreader.settings.BaconReaderStrings
import com.joancomasfdz.patches.baconreader.core.BACONREADER
import com.joancomasfdz.patches.baconreader.core.BACONREADER_PREMIUM
import com.joancomasfdz.patches.baconreader.core.baconReaderSettings

private const val IMAGE_HELPER = "com.onelouder.baconreader.imageutils.ImageHelper"
private const val SAVE_IMAGE = "com.onelouder.baconreader.imageutils.SaveImage"
private const val SAVE_IMAGE_SERVICE = "com.onelouder.baconreader.imageutils.SaveImageService"

// BaconReader saves only the Gfycat videos it once knew: each check of "Save" matches gfycat.com,
// so a RedGIFs post's "Save" only saves it to the Reddit profile, and its video is never
// downloaded. RedGIFs' API, which the app asks for the video, needs "Fix Redgifs API".
val saveRedgifsVideos =
    patch(BaconReaderStrings.patchSaveRedgifsVideos) {
        description(BaconReaderStrings.patchSaveRedgifsVideosDescription)
        compatibleWith(BACONREADER, BACONREADER_PREMIUM)
        dependsOn(baconReaderSettings, fixRedgifsApi)

        execute {
            // "Save" in the browser's menu, which plays the video, and in the post's bar.
            canSaveToDevice.after {
                returnValue(SaveRedgifsVideos.canSaveToDevice(result, param(0)))
            }
            // "Where do you want to save?" instead of saving to the profile at once.
            canSaveOnDevice.after {
                returnValue(SaveRedgifsVideos.canSaveOnDevice(result, thisObject.field(saveLink)))
            }
            // RedGIFs' own name, unless a name was already chosen, such as after "already exists".
            fileName.before {
                whenNull(thisObject.field(saveFileName)) {
                    val name = SaveRedgifsVideos.fileName(thisObject.field(saveLink))
                    whenNotNull(name) { thisObject.set(saveFileName, name) }
                }
            }
            // The service saves it as a video: it looks it up, then downloads it.
            serviceIsVideo.after { returnValue(SaveRedgifsVideos.isVideo(result, param(0))) }
            // The lookup, on the service's thread. When it fails, the service reports that the
            // content can't be downloaded instead of that it was.
            serviceLookUp.before {
                whenFalse(
                    SaveRedgifsVideos.lookUp(thisObject, param(0), thisObject.field(completeFile))
                ) {
                    thisObject.set(canDownload, bool(false))
                    returnVoid()
                }
            }
        }
    }

// Whether a link's media can be saved: canResolve(url) || isCollection(url).
private val canSaveToDevice = klass(IMAGE_HELPER).method("canSaveToDevice")

private val canSaveOnDevice = klass(SAVE_IMAGE).method("canSaveOnDevice")

// The saved file's name, decided once: getFileName(), not the static getFileName(url).
private val fileName = klass(SAVE_IMAGE).method("getFileName") { paramCount(0) }

private val saveLink = klass(SAVE_IMAGE).field("link")
private val saveFileName = klass(SAVE_IMAGE).field("fileName")

// isVideo(link): Imgur videos, gfycat.com and Reddit videos.
private val serviceIsVideo = klass(SAVE_IMAGE_SERVICE).method("isVideo")

// getLink(url, folder, name): looks the media up, then downloads it into the folder.
private val serviceLookUp = klass(SAVE_IMAGE_SERVICE).method("getLink")

private val completeFile = klass(SAVE_IMAGE_SERVICE).field("completeFile")
private val canDownload = klass(SAVE_IMAGE_SERVICE).field("canDownload")
