# :core:processor — KSP Annotation Processor

## Single Responsibility

Generate compile-time schema metadata and type-safe helpers from `@PrismEntity` annotations. Validate that Room entities are compatible with Prism at compile-time, not runtime.

## Dependencies

- `:core` — consumes `@PrismEntity` annotation
- `com.google.devtools.ksp:symbol-processing-api` — KSP framework
- `com.squareup:kotlinpoet` — code generation
- Kotlin compiler APIs

## Dependents

- `:db-room` — uses generated schema helpers
- Build system — runs processor during compilation

## What's in This Module

### KSP Processor

- `PrismEntityProcessor` — main processor entry point
- Discovers `@PrismEntity` annotations
- Validates entity structure (has @PrimaryKey, valid column types)
- Generates type-safe schema constants

### Code Generation

Generated files created at compile-time in `build/generated/ksp/`:

```kotlin
// Generated for @PrismEntity class User(...)
object GeneratedUserSchema {
    const val TABLE_NAME = "user"
    const val COLUMN_ID = "id"
    const val COLUMN_NAME = "name"
    const val COLUMN_EMAIL = "email"

    fun getAllColumns(): List<String> = listOf(COLUMN_ID, COLUMN_NAME, COLUMN_EMAIL)
}
```

### Validation

At compile-time, verify:
- Entity has exactly one `@PrimaryKey`
- All property types are mappable (String, Int, Long, Float, Double, Boolean)
- Entity is a data class
- No circular references

## What MUST NOT be in This Module

- Runtime reflection (everything is compile-time)
- Database queries or connections
- UI/Compose code
- Network access
- File I/O (beyond code generation output)
- Implementation logic for data access

## Module Conventions

### Processor Structure

```kotlin
class PrismEntityProcessor : SymbolProcessor {
    override fun process(resolver: Resolver): List<KSAnnotated> {
        val symbols = resolver
            .getSymbolsWithAnnotation("dev.seenu.prism.annotation.PrismEntity")
            .filterIsInstance<KSClassDeclaration>()

        symbols.forEach { entity ->
            val generatedCode = generateSchemaFor(entity)
            // Write generated code
        }

        return emptyList()  // All symbols processed
    }
}
```

### Validation Pattern

```kotlin
private fun validateEntity(entity: KSClassDeclaration): List<String> {
    val errors = mutableListOf<String>()

    // Check for @PrimaryKey
    val hasPrimaryKey = entity.primaryConstructor
        ?.parameters
        ?.any { it.hasAnnotation("androidx.room.PrimaryKey") } ?: false

    if (!hasPrimaryKey) {
        errors += "Entity ${entity.simpleName.asString()} must have @PrimaryKey"
    }

    // Check for invalid types
    entity.primaryConstructor?.parameters?.forEach { param ->
        val typeName = param.type.resolve().declaration.simpleName.asString()
        if (typeName !in VALID_TYPES) {
            errors += "Parameter ${param.name?.asString()} has unsupported type $typeName"
        }
    }

    return errors
}
```

### Code Generation Pattern

Use KotlinPoet for generating clean, formatted code:

```kotlin
private fun generateSchemaFor(entity: KSClassDeclaration): String {
    val fileName = "Generated${entity.simpleName.asString()}Schema"
    val tableName = entity.simpleName.asString().lowercase()

    val classBuilder = TypeSpec.objectBuilder(fileName)

    // Add TABLE_NAME constant
    classBuilder.addProperty(
        PropertySpec.builder("TABLE_NAME", String::class, KModifier.CONST)
            .initializer("%S", tableName)
            .build()
    )

    // Add column constants
    entity.primaryConstructor?.parameters?.forEach { param ->
        val columnName = param.name?.asString() ?: return@forEach
        classBuilder.addProperty(
            PropertySpec.builder("COLUMN_${columnName.uppercase()}", String::class, KModifier.CONST)
                .initializer("%S", columnName)
                .build()
        )
    }

    // Add getAllColumns() function
    val allColumnsFunc = FunSpec.builder("getAllColumns")
        .returns(ParameterizedTypeName.get(List::class, String::class))
        .addStatement("return listOf(${generateColumnList(entity)})")
        .build()
    classBuilder.addFunction(allColumnsFunc)

    return FileSpec.builder("dev.seenu.prism.generated", fileName)
        .addType(classBuilder.build())
        .build()
        .toString()
}
```

## Testing

**Framework:** kotlin-compile-testing, JUnit 5

**Test Coverage:** 100% (compile-time correctness is essential)

**What to Test:**
- Processor generates correct schema for valid entities
- Processor reports errors for invalid entities
- Generated code compiles and has correct API
- Edge cases (empty entity, single column, many columns)

**Location:** `src/test/kotlin/dev/seenu/prism/processor/...`

**Example:**
```kotlin
class PrismEntityProcessorTest {
    @Test
    fun processor_generates_schema_for_simple_entity() {
        val source = SourceFile.kotlin(
            name = "User.kt",
            contents = """
                package dev.seenu.prism.sample

                import androidx.room.Entity
                import androidx.room.PrimaryKey
                import dev.seenu.prism.annotation.PrismEntity

                @PrismEntity
                @Entity
                data class User(
                    @PrimaryKey val id: Int,
                    val name: String,
                    val email: String
                )
            """
        )

        val compilation = KotlinCompilation().apply {
            sources = listOf(source)
            processingOptions = mapOf(
                "ksp.class.path" to processorClasspath()
            )
        }

        val result = compilation.compile()

        assert(result.exitCode == KotlinCompilation.ExitCode.OK)

        val generatedFile = result.generatedFiles
            .find { it.name.contains("GeneratedUserSchema") }
        assertNotNull(generatedFile)

        val content = generatedFile?.readText() ?: ""
        assertContains(content, "TABLE_NAME")
        assertContains(content, "COLUMN_ID")
        assertContains(content, "COLUMN_NAME")
    }

    @Test
    fun processor_fails_if_entity_missing_primary_key() {
        val source = SourceFile.kotlin(
            name = "BadEntity.kt",
            contents = """
                package dev.seenu.prism.sample

                import androidx.room.Entity
                import dev.seenu.prism.annotation.PrismEntity

                @PrismEntity
                @Entity
                data class BadEntity(
                    val id: Int,
                    val name: String
                )
            """
        )

        val compilation = KotlinCompilation().apply {
            sources = listOf(source)
        }

        val result = compilation.compile()

        assert(result.exitCode == KotlinCompilation.ExitCode.COMPILATION_ERROR)
        assertContains(result.messages, "must have @PrimaryKey")
    }
}
```

## Code Organization

```
core/processor/
├── CLAUDE.md (this file)
├── build.gradle.kts
├── resources/
│   └── META-INF/
│       └── services/
│           └── com.google.devtools.ksp.processing.SymbolProcessor
└── src/
    ├── main/kotlin/dev/seenu/prism/processor/
    │   ├── PrismEntityProcessor.kt
    │   ├── EntityValidator.kt
    │   ├── SchemaCodeGenerator.kt
    │   └── ...
    └── test/kotlin/dev/seenu/prism/processor/
        ├── PrismEntityProcessorTest.kt
        └── ...
```

## KSP Registration

The processor must be registered with KSP via `META-INF/services/com.google.devtools.ksp.processing.SymbolProcessor`:

**File:** `resources/META-INF/services/com.google.devtools.ksp.processing.SymbolProcessor`

```
dev.seenu.prism.processor.PrismEntityProcessor
```

Also register the processor provider:

**File:** `resources/META-INF/services/com.google.devtools.ksp.processing.SymbolProcessorProvider`

```
dev.seenu.prism.processor.PrismEntityProcessorProvider
```

## Integration with Build

Users enable the processor in their `build.gradle.kts`:

```gradle
plugins {
    id("com.google.devtools.ksp") version "1.9.21-1.0.16"
}

dependencies {
    ksp("dev.seenu.prism:prism-core-processor:1.2.0")
}
```

The processor runs automatically during compilation and generates helpers in `build/generated/ksp/`.

## Adding New Validations

To add a new validation rule:

1. Add to `EntityValidator.validate()`
2. Return descriptive error message
3. Add test case for both success and failure
4. Update documentation if user-facing

Example:
```kotlin
fun validateEntity(entity: KSClassDeclaration): List<String> {
    val errors = mutableListOf<String>()
    // ... existing validations

    // NEW: Ensure no nested data classes
    entity.primaryConstructor?.parameters?.forEach { param ->
        val type = param.type.resolve()
        if (type.declaration is KSClassDeclaration) {
            val classDecl = type.declaration as KSClassDeclaration
            if (classDecl.classKind == ClassKind.DATA_CLASS) {
                errors += "Parameter ${param.name?.asString()} cannot be a nested data class"
            }
        }
    }

    return errors
}
```

## Links

- Core module: `../CLAUDE.md`
- Architecture: `../../docs/architecture.md`
- KSP docs: https://kotlinlang.org/docs/ksp-overview.html
- Root CLAUDE.md: `../../CLAUDE.md`
