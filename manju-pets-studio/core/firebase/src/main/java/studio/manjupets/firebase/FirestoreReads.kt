package studio.manjupets.firebase

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

suspend fun Query.readSnapshot(fromCache: Boolean = false): QuerySnapshot =
    if (fromCache) get(Source.CACHE).await() else get(Source.DEFAULT).await()

suspend fun DocumentReference.readSnapshot(fromCache: Boolean = false): DocumentSnapshot =
    if (fromCache) get(Source.CACHE).await() else get(Source.DEFAULT).await()
