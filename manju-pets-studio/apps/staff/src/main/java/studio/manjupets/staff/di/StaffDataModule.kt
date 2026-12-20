package studio.manjupets.staff.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import studio.manjupets.staff.data.CloudinaryServicePhotoUploader
import studio.manjupets.staff.data.FirestoreStaffRepository
import studio.manjupets.staff.data.ServicePhotoUploader
import studio.manjupets.staff.data.StaffRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class StaffDataModule {
    @Binds
    @Singleton
    abstract fun bindStaffRepository(impl: FirestoreStaffRepository): StaffRepository

    @Binds
    @Singleton
    abstract fun bindServicePhotoUploader(impl: CloudinaryServicePhotoUploader): ServicePhotoUploader
}
