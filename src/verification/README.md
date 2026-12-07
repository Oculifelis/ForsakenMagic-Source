# Development checks

Run the Gradle tasks build and runGameTestServer with --no-daemon for the separate check mod. The ordinary mod jar includes main output only; the verification classes, data and mouse guard are excluded.

The item check walks the live registry and validates every owned item's English name and modern model definition. The recipe check parses recipe resources and verifies unconditional entries in the live recipe manager. Conditional entries are counted separately; their activation remains with NeoForge. Existing server self-tests are enabled where present.

The separate verificationClient run has its own directory and development-only mouse guard. Client verification is a separate acceptance step.

Configuration reference: [ModDevGradle source sets and runs](https://github.com/neoforged/ModDevGradle#isolated-source-sets).

The client probe creates a fresh creative world, tests that the development mouse mixin cancels a deliberate grab, grants research only to its local test player, opens the normal Thaumonomicon item and verifies the selected category and visible entries. A fresh screenshot and the complete client log are required for acceptance. The selected category is seeded through the book's remembered-tab state; this is not a physical input test.
