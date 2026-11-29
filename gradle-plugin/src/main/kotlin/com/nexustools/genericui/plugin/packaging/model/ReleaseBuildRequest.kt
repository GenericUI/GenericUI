package com.nexustools.genericui.plugin.packaging.model

import com.nexustools.genericui.plugin.packaging.config.GenericUiPackagingConfig
import java.io.File

/**
 * Parameterizes a single release packaging invocation for a specific platform, architecture,
 * build variant (`"development"` or `"production"`), input staging directory, and output directory.
 */
data class ReleaseBuildRequest(
    val platform: ReleaseTargetPlatform,
    val arch: ReleaseCpuArch,
    val variant: String = "production",
    val inputDir: File,
    val outputDir: File,
    val formats: List<ReleasePackageFormat>,
    val packagingConfig: GenericUiPackagingConfig = GenericUiPackagingConfig(),
    val toolkit: String? = when (platform) {
        ReleaseTargetPlatform.LINUX_GTK -> "gtk"
        ReleaseTargetPlatform.LINUX_KDE -> "kde"
        else -> null
    }
)
