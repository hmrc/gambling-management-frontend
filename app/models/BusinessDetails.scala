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

package models

import models.agent.AgentDetails
import play.api.libs.json.{Json, OFormat}

final case class BusinessDetails(
  businessName: Option[String],
  addressLine1: Option[String],
  addressLine2: Option[String],
  addressLine3: Option[String],
  addressLine4: Option[String],
  postcode: Option[String],
  country: Option[String],
  phoneNumber: Option[String],
  mobileNumber: Option[String],
  faxNumber: Option[String],
  emailAddress: Option[String]
)

object BusinessDetails {
  implicit val format: OFormat[BusinessDetails] = Json.format[BusinessDetails]
  private val ukCountries                       = List("United Kingdom", "Isle of Man", "Guernsey", "Jersey")

  def fromAgentDetails(details: AgentDetails): BusinessDetails =
    BusinessDetails(
      businessName = details.businessName,
      addressLine1 = details.addressLine1,
      addressLine2 = details.addressLine2,
      addressLine3 = details.addressLine3,
      addressLine4 = details.addressLine4,
      postcode = details.postcode,
      country = filterCountryCodes(details.country),
      phoneNumber = details.phoneNumber,
      mobileNumber = details.mobilePhoneNumber,
      faxNumber = details.faxNumber,
      emailAddress = details.email
    )

  private def filterCountryCodes(code: Option[String]) =
    code match
      case Some(c) if ukCountries.contains(c.trim) => None
      case _                                       => code
}
