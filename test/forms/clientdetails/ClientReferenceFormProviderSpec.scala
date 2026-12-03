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

package forms.clientdetails

import org.scalatest.OptionValues
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers

class ClientReferenceFormProviderSpec extends AnyFreeSpec with Matchers with OptionValues {

  private val form = new ClientReferenceFormProvider()()

  "ClientReferenceFormProvider" - {

    "must trim leading and trailing spaces" in {
      form.bind(Map("value" -> "  AB123  ")).value.value mustBe "AB123"
    }

    "must trim recurring spaces spaces" in {
      form.bind(Map("value" -> "    AB123    ZX321    ")).value.value mustBe "AB123 ZX321"
    }

    "must reject a client reference that is longer then 20 characters" in {
      form.bind(Map("value" -> "012345678901234567890")).errors.map(_.message) mustBe Seq(
        "agent.clientReference.error.length"
      )
    }

    "must allow UPPER & lower case & digits" in {
      form.bind(Map("value" -> "AbCdEf1234567890")).value.value mustBe "AbCdEf1234567890"
    }

    "must allow period" in {
      form.bind(Map("value" -> "test.test")).value.value mustBe "test.test"
    }

    "must allow open bracket (" in {
      form.bind(Map("value" -> "test(test")).value.value mustBe "test(test"
    }

    "must allow close bracket )" in {
      form.bind(Map("value" -> "test)test")).value.value mustBe "test)test"
    }

    "must allow forward slash /" in {
      form.bind(Map("value" -> "test/test")).value.value mustBe "test/test"
    }

    "must allow dash -" in {
      form.bind(Map("value" -> "test-test")).value.value mustBe "test-test"
    }

    "must allow amp &" in {
      form.bind(Map("value" -> "test&test")).value.value mustBe "test&test"
    }

    "must allow apostrophe '" in {
      form.bind(Map("value" -> "test'test")).value.value mustBe "test'test"
    }

    "must allow comma ," in {
      form.bind(Map("value" -> "test,test")).value.value mustBe "test,test"
    }

    "must allow space" in {
      form.bind(Map("value" -> "test test")).value.value mustBe "test test"
    }

    "must not allow back slash" in {
      form.bind(Map("value" -> "\\")).errors.map(_.message) mustBe Seq("agent.clientReference.error.invalid")
    }

    "must not allow hash #" in {
      form.bind(Map("value" -> "#")).errors.map(_.message) mustBe Seq("agent.clientReference.error.invalid")
    }

    "must not allow percent %" in {
      form.bind(Map("value" -> "%")).errors.map(_.message) mustBe Seq("agent.clientReference.error.invalid")
    }

  }
}
