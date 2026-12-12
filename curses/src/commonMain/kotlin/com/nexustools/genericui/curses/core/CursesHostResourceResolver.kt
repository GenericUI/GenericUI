package com.nexustools.genericui.curses.core

import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolverNativeImpl

/**
 * Creates the real host-platform [ResourceResolverNativeImpl] for `:curses`.
 */
internal expect fun createCursesHostResourceResolver(): ResourceResolverNativeImpl

internal fun cursesCandidateResourcePaths(resId: ResourceID): List<String> {
    val registered = Resources.activeTable.findResourceId(resId.id)
        ?: Resources.activeTable.findResourceId(resId.type, resId.name)
        ?: resId
    val canonical = registered.canonicalRelativePath.replace('\\', '/').trimStart('/')
    val rel = registered.relativePath.ifEmpty { resId.relativePath }.replace('\\', '/').trimStart('/')
    val stripped = ResourceID.stripScopePrefix(canonical)
    val fileName = canonical.substringAfterLast('/').ifEmpty { resId.name }
    return buildList {
        if (canonical.isNotEmpty()) {
            add(canonical)
            add("resources/$canonical")
        }
        if (stripped.isNotEmpty() && stripped != canonical) {
            add(stripped)
        }
        if (rel.isNotEmpty()) {
            add(rel)
            add("resources/$rel")
            add("assets/$rel")
        }
        add("assets/${resId.type.directoryName}/$fileName")
        add("${resId.type.directoryName}/$fileName")
    }.distinct()
}
