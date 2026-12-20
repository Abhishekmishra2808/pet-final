package studio.manjupets.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessPolicyTest {
    private val customer = UserProfile("u1", "a@example.com", "Asha", AppRole.CUSTOMER, disabled = false)
    private val staff = customer.copy(role = AppRole.STAFF)
    private val disabledAdmin = customer.copy(role = AppRole.ADMIN, disabled = true)

    @Test
    fun customerCannotEnterStaffOrAdminApps() {
        assertTrue(AccessPolicy.allows(customer, AppRole.CUSTOMER))
        assertFalse(AccessPolicy.allows(customer, AppRole.STAFF))
        assertFalse(AccessPolicy.allows(customer, AppRole.ADMIN))
    }

    @Test
    fun disabledAccountsAreRejected() {
        assertFalse(AccessPolicy.allows(disabledAdmin, AppRole.ADMIN))
        assertFalse(AccessPolicy.allows(null, AppRole.CUSTOMER))
        assertTrue(AccessPolicy.allows(staff, AppRole.STAFF))
    }
}
