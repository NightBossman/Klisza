# Dependencies supply their own consumer rules; avoid keeping whole packages.

# WorkManager persists this name across process restarts and app updates.
-keepnames class pl.nightbosman.klisza.MediaEnrichmentWorker
