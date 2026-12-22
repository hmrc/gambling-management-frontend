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

import models.addresslookup.{ConfirmPageLabels, EditPageLabels, International, LookupPageLabels, SelectPageLabels}
import play.api.i18n.Messages
import play.api.libs.json.{Format, Json}

object BusinessAddressMessages {
  def selectPageLabels(implicit messages: Messages): SelectPageLabels = SelectPageLabels(
    title = Some("businessAddressSelectAddress.title"),
    heading = Some("businessAddressSelectAddress.heading"),
    headingWithPostcode = Some("businessAddressSelectAddress.headingWithPostcode"),
    proposalListLabel = Some("businessAddressSelectAddress.proposalListLabel"),
    submitLabel = Some("businessAddressSelectAddress.submit"),
    searchAgainLinkText = Some("businessAddressSelectAddress.searchAgain"), // TODO: this one NOT being used
    editAddressLinkText = Some("businessAddressSelectAddress.manualAddress")
  ).messages

  def lookupPageLabels(implicit messages: Messages): LookupPageLabels = LookupPageLabels(
    title = Some("businessAddressLookupAddress.title"),
    heading = Some("businessAddressLookupAddress.heading"),
    filterLabel = Some("businessAddressLookupAddress.filter"),
    postcodeLabel = Some("businessAddressLookupAddress.postcode"),
    submitLabel = Some("businessAddressLookupAddress.submit"),
    noResultsFoundMessage = Some("businessAddressLookupAddress.noResults"),
    resultLimitExceededMessage = Some("businessAddressLookupAddress.tooManyResults"),
    manualAddressLinkText = Some("businessAddressLookupAddress.manualAddress")
  ).messages

  def confirmPageLabels(implicit messages: Messages): ConfirmPageLabels = ConfirmPageLabels(
    title = Some("businessAddressConfirmAddress.title"),
    heading = Some("businessAddressConfirmAddress.heading"),
    submitLabel = Some("businessAddressConfirmAddress.submit"),
    searchAgainLinkText = Some("businessAddressConfirmAddress.searchAgain"), // TODO: this one is being used
    changeLinkText = Some("businessAddressConfirmAddress.change")
  ).messages

  def editPageLabels(implicit messages: Messages): EditPageLabels = EditPageLabels(
    title = Some("businessAddressManualAddressUk.title"),
    heading = Some("businessUKAddress.heading"),
    line1Label = Some("businessUKAddress.addressLine1"),
    line2Label = Some("businessUKAddress.addressLine2"),
    line3Label = Some("businessUKAddress.townOrCity"),
    townLabel = Some("businessUKAddress.County"),
    postcodeLabel = Some("businessUKAddress.Postcode"),
    countryLabel = None,
    submitLabel = Some("site.continue")
  ).messages

  def international(implicit messages: Messages) = International( // TODO: doesnt seem to be used
    EditPageLabels(
      title = Some("businessNonUKAddress.title"),
      heading = Some("businessNonUKAddress.heading"),
      line1Label = Some("businessNonUKAddress.addressLine1"),
      line2Label = Some("businessNonUKAddress.addressLine2"),
      line3Label = Some("businessNonUKAddress.addressLine3"),
      townLabel = Some("businessNonUKAddress.townOrCity"),
      postcodeLabel = Some("businessNonUKAddress.Region"),
      countryLabel = Some("businessNonUKAddress.Country"),
      submitLabel = Some("site.continue")
    ).messages
  )

  def countryPickerLabels(implicit messages: Messages): CountryPickerLabels =
    CountryPickerLabels(
      title = Some("businessAddressCountryPicker.title"),
      heading = Some("businessAddressCountryPicker.heading"),
      countryLabel = Some("businessAddressCountryPicker.countryLabel"),
      None,
      submitLabel = Some("site.continue")
    ).messages

}
