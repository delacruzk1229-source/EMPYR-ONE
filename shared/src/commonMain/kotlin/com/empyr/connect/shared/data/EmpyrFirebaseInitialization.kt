package com.empyr.connect.shared.data

/**
 * Must be called once by each native app before accessing EmpyrFirebase.
 * Each platform initializes the same Firebase project with its own native
 * configuration and identity provider setup.
 */
expect fun initializeEmpyrFirebase()
