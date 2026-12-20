package studio.manjupets.customer.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import studio.manjupets.customer.data.CustomerRepository
import studio.manjupets.customer.data.FirestoreCustomerRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CustomerDataModule {
    @Binds
    @Singleton
    abstract fun bindCustomerRepository(impl: FirestoreCustomerRepository): CustomerRepository
}
