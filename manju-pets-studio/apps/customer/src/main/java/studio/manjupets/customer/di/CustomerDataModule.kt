package studio.manjupets.customer.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import studio.manjupets.customer.data.CustomerEngagementRepository
import studio.manjupets.customer.data.CustomerPaymentGateway
import studio.manjupets.customer.data.CustomerRepository
import studio.manjupets.customer.data.FirestoreCustomerEngagementRepository
import studio.manjupets.customer.data.FirestoreCustomerRepository
import studio.manjupets.customer.data.SparkFreePaymentGateway
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CustomerDataModule {
    @Binds
    @Singleton
    abstract fun bindCustomerRepository(impl: FirestoreCustomerRepository): CustomerRepository

    @Binds
    @Singleton
    abstract fun bindCustomerEngagementRepository(
        impl: FirestoreCustomerEngagementRepository,
    ): CustomerEngagementRepository

    @Binds
    @Singleton
    abstract fun bindCustomerPaymentGateway(impl: SparkFreePaymentGateway): CustomerPaymentGateway
}
