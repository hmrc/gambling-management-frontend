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

import play.api.i18n.Messages
import play.api.libs.json.{Format, Json}

case class CountryPickerLabels(
                                title: Option[String] = None,
                                heading: Option[String] = None,
                                countryLabel: Option[String] = None,
                                afterHeadingText: Option[String] = None,
                                submitLabel: Option[String] = None
                              ) {
  def messages(implicit messages: Messages): CountryPickerLabels =
    copy(
      title = title.map(messages(_)),
      heading = heading.map(messages(_)),
      countryLabel = countryLabel.map(messages(_)),
      afterHeadingText = afterHeadingText.map(messages(_)),
      submitLabel = submitLabel.map(messages(_))
    )
}

object CountryPickerLabels {
  implicit val fmt: Format[CountryPickerLabels] =
    Json.format[CountryPickerLabels]
}