package com.nexustools.genericui.plugin

import com.nexustools.knode.gradle.KNodeKonanCompilerShim
import java.io.File

/**
 * Compiler runner shim for GenericUI native shared-library builds extending
 * [KNodeKonanCompilerShim] so ASM/constant-pool `-Xcached-library` patching, stamp
 * generation, and `@argfile` `konanc` invocation are shared directly with KNode.
 */
open class GenericUiKonanCompilerShim : KNodeKonanCompilerShim() {

    companion object : GenericUiKonanCompilerShim() {

        @JvmStatic
        fun hostKonanTargetName(): String = KNodeKonanCompilerShim.hostKonanTargetName()

        @JvmStatic
        fun isWindowsHost(): Boolean = KNodeKonanCompilerShim.isWindowsHost()
    }
}
