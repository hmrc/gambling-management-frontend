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

import models.addresslookup.*
import play.api.i18n.Messages

object AddressLookupSectionLabels {
  def businessAddress(implicit messages: Messages): AddressLookupLabels =

    AddressLookupLabels(
      en = AddressLookupLabelContent(
        appLevelLabels = AppLevelLabels(
          navTitle = messages("service.name")
        ),
        selectPageLabels = Some(BusinessAddressMessages.selectPageLabels),
        lookupPageLabels = Some(BusinessAddressMessages.lookupPageLabels),
        confirmPageLabels = Some(BusinessAddressMessages.confirmPageLabels),
        editPageLabels = Some(BusinessAddressMessages.editPageLabels),
        international = Some(BusinessAddressMessages.international),
        countryPickerLabels = Some(BusinessAddressMessages.countryPickerLabels)
      ),
      cy = AddressLookupLabelContent(
        appLevelLabels = AppLevelLabels(
          navTitle = messages("service.name")
        ),
        selectPageLabels = Some(BusinessAddressMessages.selectPageLabels),
        lookupPageLabels = Some(BusinessAddressMessages.lookupPageLabels),
        confirmPageLabels = Some(BusinessAddressMessages.confirmPageLabels),
        editPageLabels = Some(BusinessAddressMessages.editPageLabels),
        international = Some(BusinessAddressMessages.international),
        countryPickerLabels = Some(BusinessAddressMessages.countryPickerLabels)
      )
    )
}
