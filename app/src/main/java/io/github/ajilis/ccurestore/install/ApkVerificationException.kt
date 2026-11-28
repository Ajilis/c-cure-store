package io.github.ajilis.ccurestore.install

import java.io.IOException

/** Refus d'installer un APK qui ne correspond pas à ce que le catalogue annonce. */
class ApkVerificationException(val reason: Reason, detail: String? = null) :
    IOException(detail ?: reason.name) {

    enum class Reason {
        /** Le SHA-256 du fichier ne correspond pas au catalogue. */
        HASH_MISMATCH,

        /** Android ne parvient pas à lire l'APK ou sa signature. */
        UNREADABLE,

        /** L'APK contient un autre nom de paquet que celui de la fiche. */
        WRONG_PACKAGE,

        /** Le certificat ne fait pas partie de ceux épinglés dans la fiche. */
        UNEXPECTED_SIGNER,

        /** Le certificat diffère de celui de l'application déjà installée. */
        SIGNER_CHANGED,
    }
}
