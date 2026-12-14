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

package models.addresslookup

import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.{JsError, JsNumber, Json}

import java.time.LocalDate

class AddressFromLookupSpec extends AnyWordSpec with Matchers {

  "AddressFromLookup format" should {

    "serialize and deserialize correctly" in {

      val model = AddressFromLookup("line1", Some("Line2"), Some("Line3"), Some("Line4"), Some("AA1 1AA"), Some("GB"))

      val json = Json.toJson(model)

      (json \ "postcode").as[String] shouldBe "AA1 1AA"
      (json \ "country").as[String]  shouldBe "GB"

      json.as[AddressFromLookup] shouldBe model
    }

    "serialize correctly when optional fields are empty" in {

      val model = AddressFromLookup("line1", None, None, None, None, None)

      val json = Json.toJson(model)

      json.as[AddressFromLookup] shouldBe model
    }
  }
}
