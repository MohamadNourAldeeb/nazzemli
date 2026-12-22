package com.nazzemli.app.ui.theme

import com.nazzemli.app.util.Messages

/** نص الواجهة باللغتين: الفصحى أو الإنجليزية حسب الإعدادات */
fun L(ar: String, en: String): String = if (Messages.english) en else ar

val isEnglish: Boolean get() = Messages.english
