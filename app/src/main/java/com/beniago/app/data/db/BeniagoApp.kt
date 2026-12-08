package com.beniago.app

import android.app.Application
import com.beniago.app.data.db.BeniagoDatabase
import com.beniago.app.data.repository.BeniagoRepository

class BeniagoApp : Application() {

    val database: BeniagoDatabase by lazy {
        BeniagoDatabase.getInstance(this)
    }

    val repository: BeniagoRepository by lazy {
        BeniagoRepository(database)
    }
}
