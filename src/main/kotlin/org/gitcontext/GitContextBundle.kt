package org.gitcontext

import com.intellij.DynamicBundle
import org.jetbrains.annotations.Nls
import org.jetbrains.annotations.PropertyKey

private const val BUNDLE = "messages.GitContextBundle"

internal object GitContextBundle {
    private val instance = DynamicBundle(GitContextBundle::class.java, BUNDLE)

    fun message(@PropertyKey(resourceBundle = BUNDLE) key: String): @Nls String = instance.getMessage(key)
}
