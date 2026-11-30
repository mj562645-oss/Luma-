# Luma OS release keep rules.
#
# Minification is disabled in Phase 1 (see app/build.gradle.kts). These rules exist so
# that turning it on in Phase 7 is a deliberate change rather than a debugging session.

# The assistant IPC contract is reflected over a Bundle of primitives only, so nothing in
# it needs keeping. Room and Compose ship their own consumer rules.
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
