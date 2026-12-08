package com.coinlore.cryptoapi.scaladsl

import scala.collection.immutable.VectorMap

// Lenient readers from JSON into the models: a missing, null or mistyped field reads as None or empty.
private[scaladsl] object Read {

  implicit final class Fields(private val j: Json) extends AnyVal {
    def str(key: String): Option[String] = j(key).asString
    def id(key: String): String = str(key).getOrElse("")
    def dec(key: String): Option[BigDecimal] = j(key).asBigDecimal
    def int(key: String): Option[Int] = j(key).asInt
    def int0(key: String): Int = int(key).getOrElse(0)
    def long(key: String): Option[Long] = j(key).asLong
    def long0(key: String): Long = long(key).getOrElse(0L)
    def dbl(key: String): Option[Double] = j(key).asDouble
    def bool(key: String): Boolean = j(key).asBoolean.getOrElse(false)
    def json(key: String): Json = j(key)
    def strs(key: String): Vector[String] = j(key).asArray.flatMap(_.asString)
    def dbls(key: String): Vector[Option[Double]] = j(key).asArray.map(_.asDouble)

    def decMap(key: String): VectorMap[String, BigDecimal] = j(key).asObject.flatMap { case (k, v) =>
      v.asBigDecimal.map(k -> _)
    }

    def optDecMap(key: String): Option[VectorMap[String, BigDecimal]] = j(key) match {
      case _: Json.Obj => Some(decMap(key))
      case _           => None
    }

    def dblMap(key: String): VectorMap[String, Option[Double]] = j(key).asObject.map { case (k, v) => k -> v.asDouble }

    def obj[T](key: String)(f: Json => T): Option[T] = j(key) match {
      case o: Json.Obj => Some(f(o))
      case _           => None
    }

    def list[T](key: String)(f: Json => T): Vector[T] = j(key).asArray.collect { case o: Json.Obj => f(o) }

    def objMap[T](key: String)(f: Json => T): VectorMap[String, T] = j(key).asObject.collect {
      case (k, o: Json.Obj) => k -> f(o)
    }
  }
}
