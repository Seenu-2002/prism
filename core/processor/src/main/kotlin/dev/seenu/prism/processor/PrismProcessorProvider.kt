package dev.seenu.prism.processor

import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.processing.SymbolProcessorProvider

/**
 * KSP [SymbolProcessorProvider] that creates instances of [PrismProcessor].
 *
 * This provider is registered via META-INF/services and is automatically
 * discovered by the KSP compilation pipeline.
 */
class PrismProcessorProvider : SymbolProcessorProvider {
    override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor {
        return PrismProcessor(
            codeGenerator = environment.codeGenerator,
            logger = environment.logger,
            options = environment.options
        )
    }
}
