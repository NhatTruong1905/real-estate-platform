# Property image catalog and seller overview

Files stay in R2. `property_image` stores the property FK, managed object key, public URL, and zero-based display order. The API keeps `images: string[]`; the first entry is the cover. List requests fetch metadata in one batch for the requested properties. Detail requests fetch the whole gallery from SQL. Regular reads no longer call `ListObjectsV2`.

## Existing databases

1. Pause property edits/uploads during cutover, including writes from old backend instances. Keep the previous backend available for reads until the backfill succeeds.
2. From `real-estate-backend`, compile and prepare the runtime classpath:

   ```powershell
   .\mvnw.cmd -q -DskipTests compile dependency:build-classpath '-Dmdep.outputFile=target/runtime-classpath.txt'
   $imageCatalogClasspath = 'target/classes;' + (Get-Content target/runtime-classpath.txt -Raw).Trim()
   java -cp $imageCatalogClasspath com.ndnt.tools.storage.PropertyImageBackfill
   ```

3. Inspect the `DRY RUN` counts and generated manifest in `target/`. It includes properties with no images and preserves the previous lexicographic R2 ordering. No database or R2 changes occur in dry-run mode. Local configuration is loaded from `src/main/resources/application.properties` and optional `application-secret.properties`; JVM properties/environment overrides take precedence. The tool does not activate other Spring profiles.
4. Apply and backfill:

   ```powershell
   java -cp $imageCatalogClasspath com.ndnt.tools.storage.PropertyImageBackfill --apply
   ```

   The tool creates the table/index from the MySQL or PostgreSQL `005_*_forward.sql` if absent, locks existing property rows, lists R2 images only for properties without metadata, writes a manifest before commit, and inserts the catalog transactionally. It never uploads/deletes objects or replaces existing metadata. Failure rolls back inserts; MySQL DDL remains additive. Re-running skips populated galleries and does not duplicate rows. Keep the manifests as the migration evidence; they are generated under ignored `target/`.
5. Deploy/restart every backend instance with the new reader/writer, verify image counts/URLs, and resume edits. **Do not keep old writers running after backfill**: they do not update the new catalog. For a fresh empty database, apply only the matching forward SQL. Do not re-run historical migration `003_remove_property_image.sql` after `005`.

If applying SQL manually in MySQL Workbench, select the configured application database first and run `005_property_image_mysql_forward.sql` once, then run the backfill tool. Creating an empty table alone does not migrate the existing galleries. Keep the table if rolling back application code; dropping it would discard the metadata.

## Write and cleanup behavior

Property saves lock the parent row, validate ownership/retained URLs, enforce at most 10 images with no duplicates, and persist the requested order in the same transaction. New uploads keep rollback cleanup intents. Removed images are retired after commit; cleanup checks SQL references before deleting any object. Rolling back a save restores metadata and preserves retained objects. Backfill preserves all existing managed objects even if a legacy gallery exceeds the current upload limit; it does not delete excess images.

## Seller overview

`GET /api/secure/seller/overview`, authenticated by the existing system JWT, returns the normal `{message,data}` envelope. The service resolves the current active user from the security context; it never accepts a seller ID from the client.

`data` contains `totalProperties`, `publishedProperties`, `pendingProperties`, `rejectedProperties`, `deletedProperties`, `totalCustomers`, `waitingCustomers`, `recentProperties` (at most 4), and `recentCustomers` (at most 5). Property counters use SQL grouping. Customer counters group by customer/property and use the newest interaction ID's status, matching the existing customer screen; self-interactions and other owners' properties are excluded. Recent properties keep modified/created descending order with ID as the tie breaker. The endpoint has no R2 dependency for reads and does not load the complete property/interaction history into memory.

Controller: `controllers/api/dashboard/SellerOverviewApiController`; service contract/implementation: `services/interfaces/dashboard/SellerOverviewService`, `services/impl/dashboard/SellerOverviewServiceImpl`; SQL access stays in `repositories/PropertyRepository` and `InteractionRepository`.
