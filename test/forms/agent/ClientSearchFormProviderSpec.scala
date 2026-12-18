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

package forms.agent

import org.scalatest.OptionValues
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers

class ClientSearchFormProviderSpec extends AnyFreeSpec with Matchers with OptionValues {

  private val form = new ClientSearchFormProvider()()

  "ClientSearchFormProvider" - {

    "must bind a search term" in {
      form.bind(Map("search" -> "ABC")).value.value mustBe "ABC"
    }

    "must reject a blank search" in {
      form.bind(Map("search" -> "")).errors.map(_.message) mustBe Seq("clientList.search.error.required")
    }

    "must reject a search of only spaces" in {
      form.bind(Map("search" -> "   ")).errors.map(_.message) mustBe Seq("clientList.search.error.required")
    }
  }
}
