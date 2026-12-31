/*
 * Copyright (C) 2016/2026 Litote
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.litote.kmongo.util

public object KotlinxDatetimeLoader {

    // Calling Class.forName multiple times can cause severe performance issues if the class does not exist:
    // each class is looked up only once (thread-safe).
    private val isDatetimeAvailable: Boolean by lazy { isClassAvailable("kotlinx.datetime.LocalDate") }
    private val isInstantAvailable: Boolean by lazy { isClassAvailable("kotlinx.datetime.Instant") }

    private fun isClassAvailable(className: String): Boolean =
        try {
            Class.forName(className)
            true
        } catch (e: ClassNotFoundException) {
            false
        } catch (e: LinkageError) {
            false
        }

    /**
     * Returns [loadSerializersAndDeserializers] if kotlinx-datetime is available, [empty] otherwise.
     *
     * `kotlinx.datetime.Instant` may be missing: use [loadKotlinxInstant] for this class.
     */
    public fun <T> loadKotlinxDateTime(loadSerializersAndDeserializers: () -> T, empty: () -> T): T =
        if (isDatetimeAvailable) loadSerializersAndDeserializers() else empty()

    /**
     * Returns [loadSerializersAndDeserializers] if `kotlinx.datetime.Instant` is available, [empty] otherwise.
     *
     * Since kotlinx-datetime 0.7, only the artifacts with the `-0.6.x-compat` version suffix contain this class.
     */
    public fun <T> loadKotlinxInstant(loadSerializersAndDeserializers: () -> T, empty: () -> T): T =
        if (isInstantAvailable) loadSerializersAndDeserializers() else empty()
}
