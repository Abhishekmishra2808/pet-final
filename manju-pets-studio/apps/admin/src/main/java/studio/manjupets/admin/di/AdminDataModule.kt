package studio.manjupets.admin.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import studio.manjupets.admin.data.AdminGrowthRepository
import studio.manjupets.admin.data.AdminRefundGateway
import studio.manjupets.admin.data.AdminRepository
import studio.manjupets.admin.data.FirestoreAdminGrowthRepository
import studio.manjupets.admin.data.FirestoreAdminRepository
import studio.manjupets.admin.data.SparkFreeRefundGateway
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AdminDataModule {
    @Binds
    @Singleton
    abstract fun bindAdminRepository(impl: FirestoreAdminRepository): AdminRepository

    @Binds
    @Singleton
    abstract fun bindAdminGrowthRepository(impl: FirestoreAdminGrowthRepository): AdminGrowthRepository

    @Binds
    @Singleton
    abstract fun bindAdminRefundGateway(impl: SparkFreeRefundGateway): AdminRefundGateway
}
