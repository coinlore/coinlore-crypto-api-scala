package com.coinlore.cryptoapi.scaladsl

import scala.collection.immutable.VectorMap

/** A JSON value. Numbers keep their exact text, so decimals read without rounding.
  *
  * Read nested values with `apply`, which gives [[Json.Null]] for anything missing:
  * {{{
  * val id = json("data")("id").asString
  * }}}
  */
sealed trait Json {

  /** The value of a key of an object, or [[Json.Null]]. */
  def apply(key: String): Json = this match {
    case Json.Obj(fields) => fields.getOrElse(key, Json.Null)
    case _                => Json.Null
  }

  /** The element at an index of an array, or [[Json.Null]]. */
  def apply(index: Int): Json = this match {
    case Json.Arr(items) if index >= 0 && index < items.size => items(index)
    case _                                                  => Json.Null
  }

  /** A string, or a number's text. */
  def asString: Option[String] = this match {
    case Json.Str(s) => Some(s)
    case Json.Num(t) => Some(t)
    case _           => None
  }

  /** A number, or a string holding a decimal number, exactly. */
  def asBigDecimal: Option[BigDecimal] = this match {
    case Json.Num(t)                       => Some(BigDecimal.exact(t))
    case Json.Str(s) if Json.isDecimal(s) => Some(BigDecimal.exact(s))
    case _                                 => None
  }

  def asDouble: Option[Double] = asBigDecimal.map(_.toDouble)
  def asLong: Option[Long] = asBigDecimal.filter(_.isValidLong).map(_.toLong)
  def asInt: Option[Int] = asBigDecimal.filter(_.isValidInt).map(_.toInt)

  def asBoolean: Option[Boolean] = this match {
    case Json.Bool(b) => Some(b)
    case _            => None
  }

  /** The elements of an array, or empty. */
  def asArray: Vector[Json] = this match {
    case Json.Arr(items) => items
    case _               => Vector.empty
  }

  /** The fields of an object, in order, or empty. */
  def asObject: VectorMap[String, Json] = this match {
    case Json.Obj(fields) => fields
    case _                => VectorMap.empty
  }

  def isNull: Boolean = this == Json.Null

  /** Compact JSON text. */
  override def toString: String = {
    val out = new StringBuilder
    Json.render(this, out)
    out.toString
  }
}

object Json {
  case object Null extends Json
  final case class Bool(value: Boolean) extends Json
  final case class Num(text: String) extends Json
  final case class Str(value: String) extends Json
  final case class Arr(items: Vector[Json]) extends Json
  final case class Obj(fields: VectorMap[String, Json]) extends Json

  /** Parses JSON text. Throws IllegalArgumentException if it is not valid JSON. */
  def parse(text: String): Json = new Parser(text).document()

  private val decimal = "[+-]?(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d{1,4})?".r

  private[scaladsl] def isDecimal(text: String): Boolean = decimal.pattern.matcher(text).matches()

  private def render(json: Json, out: StringBuilder): Unit = json match {
    case Null    => out ++= "null"
    case Bool(b) => out ++= b.toString
    case Num(t)  => out ++= t
    case Str(s)  => quote(s, out)
    case Arr(items) =>
      out += '['
      items.zipWithIndex.foreach { case (item, i) =>
        if (i > 0) out += ','
        render(item, out)
      }
      out += ']'
    case Obj(fields) =>
      out += '{'
      fields.zipWithIndex.foreach { case ((k, v), i) =>
        if (i > 0) out += ','
        quote(k, out)
        out += ':'
        render(v, out)
      }
      out += '}'
  }

  private def quote(s: String, out: StringBuilder): Unit = {
    out += '"'
    s.foreach {
      case '"'          => out ++= "\\\""
      case '\\'         => out ++= "\\\\"
      case '\n'         => out ++= "\\n"
      case '\r'         => out ++= "\\r"
      case '\t'         => out ++= "\\t"
      case c if c < ' ' => out ++= f"\\u${c.toInt}%04x"
      case c            => out += c
    }
    out += '"'
  }

  private final class Parser(text: String) {
    private var i = 0

    def document(): Json = {
      val value = read()
      skip()
      if (i != text.length) fail("unexpected text after the value")
      value
    }

    private def fail(why: String): Nothing = throw new IllegalArgumentException(s"invalid JSON at $i: $why")

    private def skip(): Unit = while (i < text.length && " \t\r\n".indexOf(text.charAt(i).toInt) >= 0) i += 1

    private def expect(word: String): Unit =
      if (text.startsWith(word, i)) i += word.length else fail(s"expected $word")

    private def read(): Json = {
      skip()
      if (i >= text.length) fail("unexpected end")
      text.charAt(i) match {
        case '{' => obj()
        case '[' => arr()
        case '"' => Str(string())
        case 't' => expect("true"); Bool(true)
        case 'f' => expect("false"); Bool(false)
        case 'n' => expect("null"); Null
        case c if c == '-' || c.isDigit => number()
        case c   => fail(s"unexpected '$c'")
      }
    }

    private def obj(): Json = {
      i += 1
      val fields = VectorMap.newBuilder[String, Json]
      skip()
      if (i < text.length && text.charAt(i) == '}') { i += 1; return Obj(fields.result()) }
      var more = true
      while (more) {
        skip()
        if (i >= text.length || text.charAt(i) != '"') fail("expected a key")
        val key = string()
        skip()
        expect(":")
        fields += key -> read()
        skip()
        if (i < text.length && text.charAt(i) == ',') i += 1
        else if (i < text.length && text.charAt(i) == '}') { i += 1; more = false }
        else fail("expected , or }")
      }
      Obj(fields.result())
    }

    private def arr(): Json = {
      i += 1
      val items = Vector.newBuilder[Json]
      skip()
      if (i < text.length && text.charAt(i) == ']') { i += 1; return Arr(items.result()) }
      var more = true
      while (more) {
        items += read()
        skip()
        if (i < text.length && text.charAt(i) == ',') i += 1
        else if (i < text.length && text.charAt(i) == ']') { i += 1; more = false }
        else fail("expected , or ]")
      }
      Arr(items.result())
    }

    private def string(): String = {
      i += 1
      val out = new StringBuilder
      while (true) {
        if (i >= text.length) fail("unterminated string")
        val c = text.charAt(i)
        i += 1
        c match {
          case '"' => return out.toString
          case '\\' =>
            if (i >= text.length) fail("unterminated escape")
            val e = text.charAt(i)
            i += 1
            e match {
              case '"'  => out += '"'
              case '\\' => out += '\\'
              case '/'  => out += '/'
              case 'b'  => out += '\b'
              case 'f'  => out += '\f'
              case 'n'  => out += '\n'
              case 'r'  => out += '\r'
              case 't'  => out += '\t'
              case 'u' =>
                if (i + 4 > text.length) fail("bad unicode escape")
                val hex = text.substring(i, i + 4)
                if (!hex.forall(ch => Character.digit(ch, 16) >= 0)) fail("bad unicode escape")
                out += Integer.parseInt(hex, 16).toChar
                i += 4
              case other => fail(s"bad escape \\$other")
            }
          case ctrl if ctrl < ' ' => fail("control character in string")
          case other              => out += other
        }
      }
      fail("unreachable")
    }

    private def number(): Json = {
      val start = i
      if (text.charAt(i) == '-') i += 1
      def digits(): Int = { val s = i; while (i < text.length && text.charAt(i).isDigit) i += 1; i - s }
      if (digits() == 0) fail("expected a digit")
      if (i < text.length && text.charAt(i) == '.') { i += 1; if (digits() == 0) fail("expected a digit") }
      if (i < text.length && (text.charAt(i) == 'e' || text.charAt(i) == 'E')) {
        i += 1
        if (i < text.length && (text.charAt(i) == '+' || text.charAt(i) == '-')) i += 1
        if (digits() == 0) fail("expected a digit")
      }
      Num(text.substring(start, i))
    }
  }
}
