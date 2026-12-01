/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package forms

import forms.mappings.Constraints
import generators.Generators
import org.scalacheck.Gen
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers
import org.scalatestplus.scalacheck.ScalaCheckPropertyChecks
import play.api.data.validation.{Invalid, Valid}
import views.CurrencyFormatter

import java.time.LocalDate

class ConstraintsSpec extends AnyFreeSpec with Matchers with ScalaCheckPropertyChecks with Generators with Constraints {

  "firstError" - {

    "must return Valid when all constraints pass" in {
      val result = firstError(maxLength(10, "error.length"), regexp("""^\w+$""", "error.regexp"))("foo")
      result mustEqual Valid
    }

    "must return Invalid when the first constraint fails" in {
      val result = firstError(maxLength(10, "error.length"), regexp("""^\w+$""", "error.regexp"))("a" * 11)
      result mustEqual Invalid("error.length", 10)
    }

    "must return Invalid when the second constraint fails" in {
      val result = firstError(maxLength(10, "error.length"), regexp("""^\w+$""", "error.regexp"))("")
      result mustEqual Invalid("error.regexp", """^\w+$""")
    }

    "must return Invalid for the first error when both constraints fail" in {
      val result = firstError(maxLength(-1, "error.length"), regexp("""^\w+$""", "error.regexp"))("")
      result mustEqual Invalid("error.length", -1)
    }
  }

  "minimumValue" - {

    "must return Valid for a number greater than the threshold" in {
      val result = minimumValue(1, "error.min").apply(2)
      result mustEqual Valid
    }

    "must return Valid for a number equal to the threshold" in {
      val result = minimumValue(1, "error.min").apply(1)
      result mustEqual Valid
    }

    "must return Invalid for a number below the threshold" in {
      val result = minimumValue(1, "error.min").apply(0)
      result mustEqual Invalid("error.min", 1)
    }
  }

  "maximumValue" - {

    "must return Valid for a number less than the threshold" in {
      val result = maximumValue(1, "error.max").apply(0)
      result mustEqual Valid
    }

    "must return Valid for a number equal to the threshold" in {
      val result = maximumValue(1, "error.max").apply(1)
      result mustEqual Valid
    }

    "must return Invalid for a number above the threshold" in {
      val result = maximumValue(1, "error.max").apply(2)
      result mustEqual Invalid("error.max", 1)
    }
  }

  "regexp" - {

    "must return Valid for an input that matches the expression" in {
      val result = regexp("""^\w+$""", "error.invalid")("foo")
      result mustEqual Valid
    }

    "must return Invalid for an input that does not match the expression" in {
      val result = regexp("""^\d+$""", "error.invalid")("foo")
      result mustEqual Invalid("error.invalid", """^\d+$""")
    }
  }

  "maxLength" - {

    "must return Valid for a string shorter than the allowed length" in {
      val result = maxLength(10, "error.length")("a" * 9)
      result mustEqual Valid
    }

    "must return Valid for an empty string" in {
      val result = maxLength(10, "error.length")("")
      result mustEqual Valid
    }

    "must return Valid for a string equal to the allowed length" in {
      val result = maxLength(10, "error.length")("a" * 10)
      result mustEqual Valid
    }

    "must return Invalid for a string longer than the allowed length" in {
      val result = maxLength(10, "error.length")("a" * 11)
      result mustEqual Invalid("error.length", 10)
    }
  }

  "maxDate" - {

    "must return Valid for a date before or equal to the maximum" in {

      val gen: Gen[(LocalDate, LocalDate)] = for {
        max  <- datesBetween(LocalDate.of(2000, 1, 1), LocalDate.of(3000, 1, 1))
        date <- datesBetween(LocalDate.of(2000, 1, 1), max)
      } yield (max, date)

      forAll(gen) { case (max, date) =>
        val result = maxDate(max, "error.future")(date)
        result mustEqual Valid
      }
    }

    "must return Invalid for a date after the maximum" in {

      val gen: Gen[(LocalDate, LocalDate)] = for {
        max  <- datesBetween(LocalDate.of(2000, 1, 1), LocalDate.of(3000, 1, 1))
        date <- datesBetween(max.plusDays(1), LocalDate.of(3000, 1, 2))
      } yield (max, date)

      forAll(gen) { case (max, date) =>
        val result = maxDate(max, "error.future", "foo")(date)
        result mustEqual Invalid("error.future", "foo")
      }
    }
  }

  "minDate" - {

    "must return Valid for a date after or equal to the minimum" in {

      val gen: Gen[(LocalDate, LocalDate)] = for {
        min  <- datesBetween(LocalDate.of(2000, 1, 1), LocalDate.of(3000, 1, 1))
        date <- datesBetween(min, LocalDate.of(3000, 1, 1))
      } yield (min, date)

      forAll(gen) { case (min, date) =>
        val result = minDate(min, "error.past", "foo")(date)
        result mustEqual Valid
      }
    }

    "must return Invalid for a date before the minimum" in {

      val gen: Gen[(LocalDate, LocalDate)] = for {
        min  <- datesBetween(LocalDate.of(2000, 1, 2), LocalDate.of(3000, 1, 1))
        date <- datesBetween(LocalDate.of(2000, 1, 1), min.minusDays(1))
      } yield (min, date)

      forAll(gen) { case (min, date) =>
        val result = minDate(min, "error.past", "foo")(date)
        result mustEqual Invalid("error.past", "foo")
      }
    }
  }

  "minimumCurrency" - {

    "must return Valid for a number greater than the threshold" in {
      val result = minimumCurrency(1, "error.min").apply(BigDecimal(1.01))
      result mustEqual Valid
    }

    "must return Valid for a number equal to the threshold" in {
      val result = minimumCurrency(1, "error.min").apply(1)
      result mustEqual Valid
    }

    "must return Invalid for a number below the threshold" in {
      val result = minimumCurrency(1, "error.min").apply(0.99)
      result mustEqual Invalid("error.min", CurrencyFormatter.currencyFormat(1))
    }
  }

  "maximumCurrency" - {

    "must return Valid for a number less than the threshold" in {
      val result = maximumCurrency(1, "error.max").apply(0)
      result mustEqual Valid
    }

    "must return Valid for a number equal to the threshold" in {
      val result = maximumCurrency(1, "error.max").apply(1)
      result mustEqual Valid
    }

    "must return Invalid for a number above the threshold" in {
      val result = maximumCurrency(1, "error.max").apply(1.01)
      result mustEqual Invalid("error.max", CurrencyFormatter.currencyFormat(1))
    }
  }

  "validEmailIfPresent" - {

    val maxLength     = 70
    val maxPartLength = 64

    "must return Valid for a normal email address" in {
      val result = validEmailIfPresent("error").apply("a@a.a")
      result mustEqual Valid
    }

    "must return Valid for a blank email address" in {
      val result = validEmailIfPresent("error").apply("")
      result mustEqual Valid
    }

    "must return Invalid for repeated period" in {
      val result = validEmailIfPresent("error").apply("a@a........a")
      result mustEqual Invalid("error")
    }

    "accept an email address with a total length of 70 characters" in {
      val email = ("a" * maxPartLength) + "@b.com"
      email.length mustBe maxLength

      val result = validEmailIfPresent("error").apply(email)
      result mustEqual Valid
    }

    "reject an email address with a total length greater than 70 characters" in {
      val email = ("a" * (maxPartLength + 1)) + "@b.com"
      email.length mustBe maxLength + 1

      val result = validEmailIfPresent("error").apply(email)
      result mustEqual Invalid("error")
    }

    "reject a local part longer than 64 characters" in {
      val email = ("a" * (maxPartLength + 1)) + "@b.c"
      email.length mustBe 69

      val result = validEmailIfPresent("error").apply(email)
      result mustEqual Invalid("error")
    }

    "reject a domain part longer than 64 characters" in {
      val email = "a@" + ("b" * 65)
      email.length mustBe 67

      val result = validEmailIfPresent("error").apply(email)
      result mustEqual Invalid("error")
    }

    "accept an email address with a domain part of 64 characters" in {
      val email = "a@" + ("b" * 64)
      email.length mustBe 66

      val result = validEmailIfPresent("error").apply(email)
      result mustEqual Valid
    }

    "reject invalid email formats" in {
      val invalids = Seq(
        "plainaddress",
        "missingatsign.com",
        "missingdomain@",
        "@missinglocal.com",
        "bad!chars@test.com",
        "two@@ats.com",
        "spaces are not allowed@test.com",
        ".john@gmail.com",
        "john.@gmail.com",
        "..john@gmail.com",
        "john..smith@gmail.com",
        "john@.gmail.com",
        "john@gmail.",
        "john@-gmail.com",
        "john@gmail..com",
        "john@_",
        "john@_john@---",
        "john@£.gmail.com",
        "john@---"
      )

      invalids.foreach { email =>
        withClue(s"Email: '$email'") {
          val result = validEmailIfPresent("error").apply(email)
          result mustEqual Invalid("error")
        }
      }
    }
  }

  "validFaxIfPresent" - {

    "must return Valid for a normal fax number" in {
      val result = validFaxIfPresent("error").apply("01234567890123456789")
      result mustEqual Valid
    }

    "must return Valid for a empty fax number" in {
      val result = validFaxIfPresent("error").apply("")
      result mustEqual Valid
    }

    "accept an fax number with a total length of 1 characters" in {
      val result = validFaxIfPresent("error").apply("1")
      result mustEqual Valid
    }

    "must return Valid for a fax number with spaces" in {
      val result = validFaxIfPresent("error").apply("0123 5678 0123 56789")
      result mustEqual Valid
    }

    "must return Invalid for a fax number with an invalid character" in {
      val result = validFaxIfPresent("error").apply("0123_456789")
      result mustEqual Invalid("error")
    }

    "must return Invalid for a fax number with an alpha character" in {
      val result = validFaxIfPresent("error").apply("01234A7890")
      result mustEqual Invalid("error")
    }
  }

}
