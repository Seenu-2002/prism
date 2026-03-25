package dev.seenu.prism.processor

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.validate
import dev.seenu.prism.core.annotations.PrismEntity
import dev.seenu.prism.processor.generators.SchemaMetadataGenerator

/**
 * KSP processor that scans for [@PrismEntity][PrismEntity]-annotated classes
 * and generates schema metadata used by Prism at runtime.
 *
 * ## What it generates
 *
 * For each `@PrismEntity`-annotated class, the processor generates a
 * `PrismSchema_<ClassName>` object containing:
 * - Table name and display name
 * - Column metadata (name, display name, type, nullable, hidden)
 *
 * These generated objects are collected by the Prism runtime during
 * initialization to build the complete schema without reflection.
 *
 * @param codeGenerator KSP code generator for writing output files.
 * @param logger KSP logger for warnings and errors.
 * @param options Processor options from the build configuration.
 */
class PrismProcessor(
    private val codeGenerator: CodeGenerator,
    private val logger: KSPLogger,
    private val options: Map<String, String>
) : SymbolProcessor {

    private val generator = SchemaMetadataGenerator(codeGenerator, logger)

    override fun process(resolver: Resolver): List<KSAnnotated> {
        val symbols = resolver.getSymbolsWithAnnotation(
            PrismEntity::class.qualifiedName!!
        )

        val unprocessed = mutableListOf<KSAnnotated>()

        symbols.forEach { symbol ->
            if (!symbol.validate()) {
                unprocessed.add(symbol)
                return@forEach
            }

            if (symbol is KSClassDeclaration) {
                logger.info("Processing @PrismEntity: ${symbol.qualifiedName?.asString()}")
                generator.generate(symbol)
            } else {
                logger.error(
                    "@PrismEntity can only be applied to classes",
                    symbol
                )
            }
        }

        return unprocessed
    }
}
