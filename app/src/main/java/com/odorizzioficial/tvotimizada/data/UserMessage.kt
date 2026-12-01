package com.odorizzioficial.tvotimizada.data

import androidx.annotation.StringRes
import java.io.IOException

/**
 * Erro com mensagem para a pessoa, traduzida pelo idioma do aparelho
 * (os textos ficam nos arquivos strings.xml de res/values, values-pt e values-es).
 */
class UserMessage(@StringRes val res: Int, vararg val args: Any) : IOException()
