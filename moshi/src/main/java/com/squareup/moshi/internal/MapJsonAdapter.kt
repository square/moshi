/*
 * Copyright (C) 2015 Square, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.squareup.moshi.internal

import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.Moshi
import com.squareup.moshi.rawType
import java.lang.reflect.Type

/**
 * Converts maps with string keys to JSON objects.
 *
 * TODO: support maps with other key types and convert to/from strings.
 */
internal class MapJsonAdapter<K, V>(moshi: Moshi, keyType: Type, valueType: Type) :
  JsonAdapter<Map<K, V?>?>() {
  @Suppress("UNCHECKED_CAST")
  private val keyAdapter: JsonAdapter<K> = moshi.adapter<K>(keyType).nonNull() as JsonAdapter<K>
  private val valueAdapter: JsonAdapter<V?> = moshi.adapter(valueType)

  override fun toJson(writer: JsonWriter, value: Map<K, V?>?) {
    writer.beginObject()
    // Never null because we wrap in nullSafe()
    for ((k, v) in knownNotNull(value)) {
      if (k == null) {
        throw JsonDataException("Map key is null at ${writer.path}")
      }
      writer.promoteValueToName()
      keyAdapter.toJson(writer, k)
      valueAdapter.toJson(writer, v)
    }
    writer.endObject()
  }

  override fun fromJson(reader: JsonReader): Map<K, V?> {
    val result = LinkedHashTreeMap<K, V?>()
    reader.beginObject()
    while (reader.hasNext()) {
      reader.promoteNameToValue()
      val name =
        keyAdapter.fromJson(reader) ?: throw JsonDataException("Map key is null at ${reader.path}")
      val value = valueAdapter.fromJson(reader)
      val sizeBefore = result.size
      val replaced = result.put(name, value)
      if (result.size == sizeBefore) {
        throw JsonDataException(
          "Map key '$name' has multiple values at path ${reader.path}: $replaced and $value"
        )
      }
    }
    reader.endObject()
    return result
  }

  override fun toString() = "JsonAdapter($keyAdapter=$valueAdapter)"

  companion object Factory : JsonAdapter.Factory {
    override fun create(type: Type, annotations: Set<Annotation>, moshi: Moshi): JsonAdapter<*>? {
      if (annotations.isNotEmpty()) return null
      val rawType = type.rawType
      if (rawType != Map::class.java) return null
      val keyAndValue = mapKeyAndValueTypes(type, rawType)
      return MapJsonAdapter<Any, Any>(moshi, keyAndValue[0], keyAndValue[1]).nullSafe()
    }
  }
}
