# Partial R8 optimization must preserve package access across Kotlin facade classes.
# Splitting the SequencesKt hierarchy caused IllegalAccessError on cold start.
-keeppackagenames kotlin.**
