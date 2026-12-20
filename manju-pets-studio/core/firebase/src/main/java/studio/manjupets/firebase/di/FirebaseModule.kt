package studio.manjupets.firebase.di

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Firebase clients are added in later phases.
 * This module marks the DI boundary for Auth, Firestore, and Messaging.
 * Cloud Storage and Cloud Functions are intentionally absent: both can
 * require the paid Blaze plan and are out of scope for a free Phase 1.
 */
@Module
@InstallIn(SingletonComponent::class)
object FirebaseModule
