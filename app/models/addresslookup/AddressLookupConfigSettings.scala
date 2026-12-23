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

case class AddressLookupConfigSettings(
  version: Int = 2,
  options: AddressLookupConfigOptions,
  labels: AddressLookupLabels
)

object AddressLookupConfigSettings {
  implicit val fmt: Format[AddressLookupConfigSettings] = Json.format[AddressLookupConfigSettings]
}

case class AddressLookupConfigOptions(
  continueUrl: String,
  homeNavHref: String,
  serviceHref: String,
  signOutHref: String,
  useNewGovUkServiceNavigation: Boolean = true,
  accessibilityFooterUrl: String,
  deskProServiceName: String,
  showBackButtons: Boolean,
  includeHMRCBranding: Boolean,
  ukMode: Boolean,
  pageHeadingStyle: String,
  selectPageConfig: SelectPageConfig,
  confirmPageConfig: ConfirmPageConfig,
  manualAddressEntryConfig: ManualAddressEntryConfig,
  timeoutConfig: TimeoutConfig
)

object AddressLookupConfigOptions {
  implicit val fmt: Format[AddressLookupConfigOptions] = Json.format[AddressLookupConfigOptions]
}

case class ManualAddressEntryConfig(
  line1MaxLength: Int,
  line2MaxLength: Int,
  line3MaxLength: Int,
  townMaxLength: Int,
  mandatoryFields: Map[String, Boolean],
  maxLengthErrorMessages: MaxLengthErrorMessages,
  showOrganisationName: Boolean = false
)

object ManualAddressEntryConfig {
  implicit val fmt: Format[ManualAddressEntryConfig] = Json.format[ManualAddressEntryConfig]
}

case class TimeoutConfig(timeoutAmount: Int, timeoutUrl: String, timeoutKeepAliveUrl: String)

object TimeoutConfig {
  implicit val fmt: Format[TimeoutConfig] = Json.format[TimeoutConfig]
}

case class MaxLengthErrorMessages(en: ManualAddressEntryLineContent, cy: ManualAddressEntryLineContent)

object MaxLengthErrorMessages {
  implicit val fmt: Format[MaxLengthErrorMessages] = Json.format[MaxLengthErrorMessages]
}

case class ManualAddressEntryLineContent(
  addressLine1: String = "addressLookup.manualAddressLine1",
  addressLine2: String = "addressLookup.manualAddressLine2",
  addressLine3: String = "addressLookup.manualAddressLine3",
  town: String = "addressLookup.manualAddressLine4"
) {
  def messages(implicit messages: Messages) = ManualAddressEntryLineContent(
    addressLine1 = messages(addressLine1),
    addressLine2 = messages(addressLine2),
    addressLine3 = messages(addressLine3),
    town = messages(town)
  )
}

object ManualAddressEntryLineContent {
  implicit val fmt: Format[ManualAddressEntryLineContent] = Json.format[ManualAddressEntryLineContent]
}

case class AddressLookupLabels(en: AddressLookupLabelContent, cy: AddressLookupLabelContent)

object AddressLookupLabels {
  implicit val fmt: Format[AddressLookupLabels] = Json.format[AddressLookupLabels]
}

case class AddressLookupLabelContent(
  appLevelLabels: AppLevelLabels,
  selectPageLabels: Option[SelectPageLabels] = None,
  lookupPageLabels: Option[LookupPageLabels] = None,
  confirmPageLabels: Option[ConfirmPageLabels] = None,
  editPageLabels: Option[EditPageLabels] = None,
  international: Option[International] = None,
  countryPickerLabels: Option[CountryPickerLabels] = None
)

object AddressLookupLabelContent {
  implicit val fmt: Format[AddressLookupLabelContent] = Json.format[AddressLookupLabelContent]
}

case class AppLevelLabels(navTitle: String)

object AppLevelLabels {
  implicit val fmt: Format[AppLevelLabels] = Json.format[AppLevelLabels]
}

case class SelectPageLabels(
  title: Option[String],
  heading: Option[String],
  headingWithPostcode: Option[String],
  proposalListLabel: Option[String],
  submitLabel: Option[String],
  searchAgainLinkText: Option[String],
  editAddressLinkText: Option[String]
) {
  def messages(implicit messages: Messages) = SelectPageLabels(
    title = title.map(messages(_)),
    heading = heading.map(messages(_)),
    headingWithPostcode = headingWithPostcode.map(messages(_)),
    proposalListLabel = proposalListLabel.map(messages(_)),
    submitLabel = submitLabel.map(messages(_)),
    searchAgainLinkText = searchAgainLinkText.map(messages(_)),
    editAddressLinkText = editAddressLinkText.map(messages(_))
  )
}

object SelectPageLabels {
  implicit val fmt: Format[SelectPageLabels] = Json.format[SelectPageLabels]
}

case class LookupPageLabels(
  title: Option[String],
  heading: Option[String],
  filterLabel: Option[String],
  postcodeLabel: Option[String],
  submitLabel: Option[String],
  noResultsFoundMessage: Option[String],
  resultLimitExceededMessage: Option[String],
  manualAddressLinkText: Option[String]
) {
  def messages(implicit messages: Messages) = LookupPageLabels(
    title = title.map(messages(_)),
    heading = heading.map(messages(_)),
    filterLabel = filterLabel.map(messages(_)),
    postcodeLabel = postcodeLabel.map(messages(_)),
    submitLabel = submitLabel.map(messages(_)),
    noResultsFoundMessage = noResultsFoundMessage.map(messages(_)),
    resultLimitExceededMessage = resultLimitExceededMessage.map(messages(_)),
    manualAddressLinkText = manualAddressLinkText.map(messages(_))
  )
}

object LookupPageLabels {
  implicit val fmt: Format[LookupPageLabels] = Json.format[LookupPageLabels]
}

case class ConfirmPageLabels(
  title: Option[String],
  heading: Option[String],
  submitLabel: Option[String],
  searchAgainLinkText: Option[String],
  changeLinkText: Option[String]
) {
  def messages(implicit messages: Messages) = ConfirmPageLabels(
    title = title.map(messages(_)),
    heading = heading.map(messages(_)),
    submitLabel = submitLabel.map(messages(_)),
    searchAgainLinkText = searchAgainLinkText.map(messages(_)),
    changeLinkText = changeLinkText.map(messages(_))
  )
}

object ConfirmPageLabels {
  implicit val fmt: Format[ConfirmPageLabels] = Json.format[ConfirmPageLabels]
}

case class EditPageLabels(
  title: Option[String],
  heading: Option[String],
  line1Label: Option[String],
  line2Label: Option[String],
  line3Label: Option[String],
  townLabel: Option[String],
  postcodeLabel: Option[String],
  countryLabel: Option[String],
  submitLabel: Option[String]
) {

  def messages(implicit messages: Messages): EditPageLabels =
    copy(
      title = title.map(messages(_)),
      heading = heading.map(messages(_)),
      line1Label = line1Label.map(messages(_)),
      line2Label = line2Label.map(messages(_)),
      line3Label = line3Label.map(messages(_)),
      townLabel = townLabel.map(messages(_)),
      postcodeLabel = postcodeLabel.map(messages(_)),
      countryLabel = countryLabel.map(messages(_)),
      submitLabel = submitLabel.map(messages(_))
    )
}

object EditPageLabels {
  implicit val fmt: Format[EditPageLabels] = Json.format[EditPageLabels]
}

case class International(editPageLabels: EditPageLabels)

object International {

  implicit val fmt: Format[International] =
    Json.format[International]

  def messages(editPageLabels: EditPageLabels)(implicit messages: Messages): International =
    International(
      editPageLabels = editPageLabels
    )
}
case class SelectPageConfig(proposalListLimit: Int, showSearchAgainLink: Boolean, showNoneOfTheseOption: Boolean)

object SelectPageConfig {
  implicit val fmt: Format[SelectPageConfig] = Json.format[SelectPageConfig]
}

case class ConfirmPageConfig(showConfirmChangeText: Boolean)

object ConfirmPageConfig {
  implicit val fmt: Format[ConfirmPageConfig] = Json.format[ConfirmPageConfig]
}

case class SectionConfig(
  callback: String,
  labels: AddressLookupLabels,
  booleans: ConfigBooleanValues
)

object SectionConfig {
  implicit val fmt: Format[SectionConfig] = Json.format[SectionConfig]
}

case class ConfigBooleanValues(ukMode: Boolean, showOrganisation: Boolean, showSearchAgain: Boolean)

object ConfigBooleanValues {
  implicit val fmt: Format[ConfigBooleanValues] = Json.format[ConfigBooleanValues]
}
