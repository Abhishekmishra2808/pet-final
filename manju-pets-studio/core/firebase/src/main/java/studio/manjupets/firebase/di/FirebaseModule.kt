package studio.manjupets.firebase.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import studio.manjupets.firebase.FirestoreWalkTrackingRepository
import studio.manjupets.firebase.WalkTrackingRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class FirebaseModule {
    @Binds
    @Singleton
    abstract fun bindWalkTrackingRepository(
        impl: FirestoreWalkTrackingRepository,
    ): WalkTrackingRepository
}
