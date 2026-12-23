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
import models.addresslookup.AddressLookupSectionLabels
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.{JsSuccess, JsValue, Json}

class AddressLookupConfigSettingsSpec extends AnyWordSpec with Matchers {

  val editPageLabels = EditPageLabels(
    title = Some("Enter the correspondence address"),
    heading = Some("Enter the correspondence address"),
    line1Label = Some("Address line 1"),
    line2Label = Some("Address line 2"),
    line3Label = Some("Town or city"),
    townLabel = Some("County (optional)"),
    postcodeLabel = Some("Postcode"),
    countryLabel = None,
    submitLabel = Some("Continue")
  )

  val countryPickerLabels = CountryPickerLabels(
    title = Some("Select the country or territory for the address"),
    heading = Some("Select the country or territory for the address"),
    countryLabel = Some("Select country or territory"),
    afterHeadingText = None,
    submitLabel = Some("Continue")
  )

  val labelContent = AddressLookupLabelContent(
    appLevelLabels = AppLevelLabels(navTitle = "Manage your gambling variation"),
    selectPageLabels = Some(
      SelectPageLabels(
        title = Some("Select the correspondence address"),
        heading = Some("Select the correspondence address"),
        headingWithPostcode = Some("Select the correspondence address"),
        proposalListLabel = Some("Select an address"),
        submitLabel = Some("Continue"),
        searchAgainLinkText = Some("Search again"),
        editAddressLinkText = Some("Enter the address manually")
      )
    ),
    lookupPageLabels = Some(
      LookupPageLabels(
        title = Some("Enter the correspondence address"),
        heading = Some("Enter the correspondence address"),
        filterLabel = Some("Property name or number (optional)"),
        postcodeLabel = Some("Postcode"),
        submitLabel = Some("Find address"),
        noResultsFoundMessage = Some("No addresses found"),
        resultLimitExceededMessage = Some("Too many addresses found"),
        manualAddressLinkText = Some("Enter the address manually")
      )
    ),
    confirmPageLabels = Some(
      ConfirmPageLabels(
        title = Some("Confirm the correspondence address"),
        heading = Some("Review and confirm"),
        submitLabel = Some("Confirm address"),
        searchAgainLinkText = Some("Search again"),
        changeLinkText = Some("Change")
      )
    ),
    editPageLabels = Some(editPageLabels),
    international = Some(International(editPageLabels = editPageLabels)),
    countryPickerLabels = Some(countryPickerLabels)
  )

  "AddressLookupConfigSettings" should {

    val manualAddressEntryLineContent = ManualAddressEntryLineContent(
      addressLine1 = "Enter address line 1",
      addressLine2 = "Enter address line 2",
      addressLine3 = "Enter address line 3",
      town = "Enter town or city"
    )

    val manualAddressEntryConfig = ManualAddressEntryConfig(
      line1MaxLength = 27,
      line2MaxLength = 27,
      line3MaxLength = 27,
      townMaxLength = 18,
      mandatoryFields = Map(
        "addressLine1" -> true,
        "addressLine2" -> true,
        "addressLine3" -> true,
        "town"         -> false,
        "postcode"     -> true
      ),
      maxLengthErrorMessages = MaxLengthErrorMessages(
        en = manualAddressEntryLineContent,
        cy = manualAddressEntryLineContent
      )
    )

    val timeoutConfig = TimeoutConfig(
      timeoutAmount = 900,
      timeoutUrl = "/timeout",
      timeoutKeepAliveUrl = "/keep-alive"
    )

    val options = AddressLookupConfigOptions(
      continueUrl = "/continue",
      homeNavHref = "/",
      serviceHref = "/",
      signOutHref = "/sign-out",
      accessibilityFooterUrl = "/accessibility-statement/gambling-variations",
      deskProServiceName = "gambling-variations-frontend",
      showBackButtons = true,
      includeHMRCBranding = false,
      ukMode = true,
      pageHeadingStyle = "govuk-heading-l",
      selectPageConfig = SelectPageConfig(
        proposalListLimit = 10,
        showSearchAgainLink = true,
        showNoneOfTheseOption = true
      ),
      confirmPageConfig = ConfirmPageConfig(
        showConfirmChangeText = true
      ),
      manualAddressEntryConfig = manualAddressEntryConfig,
      timeoutConfig = timeoutConfig
    )

    val labels = AddressLookupLabels(en = labelContent, cy = labelContent)

    val settings = AddressLookupConfigSettings(options = options, labels = labels)

    "round-trip through JSON (write then read produces an equal value)" in {
      val json = Json.toJson(settings)
      json.validate[AddressLookupConfigSettings] shouldBe JsSuccess(settings)
    }

    "serialise nested options and labels under their own keys" in {
      val json = Json.toJson(settings)

      (json \ "version").as[Int]                                                  shouldBe 2
      (json \ "options" \ "continueUrl").as[String]                               shouldBe "/continue"
      (json \ "options" \ "ukMode").as[Boolean]                                   shouldBe true
      (json \ "options" \ "pageHeadingStyle").as[String]                          shouldBe "govuk-heading-l"
      (json \ "options" \ "selectPageConfig" \ "showSearchAgainLink").as[Boolean] shouldBe true
      (json \ "labels" \ "en" \ "appLevelLabels" \ "navTitle").as[String]         shouldBe "Manage your gambling variation"
    }

    "print the generated JSON for use in the address-lookup-frontend stub" in {
      val json: JsValue = Json.toJson(settings)
      println(json)
      succeed
    }

    "serialise the complete lookup page content" in {
      val json = Json.toJson(settings)

      (json \ "labels" \ "en" \ "lookupPageLabels" \ "filterLabel").as[String]           shouldBe
        "Property name or number (optional)"
      (json \ "labels" \ "en" \ "lookupPageLabels" \ "manualAddressLinkText").as[String] shouldBe
        "Enter the address manually"
      (json \ "labels" \ "en" \ "confirmPageLabels" \ "submitLabel").as[String]          shouldBe "Confirm address"
    }

    "serialise the country picker page content" in {
      val json = Json.toJson(settings)

      Seq("en", "cy").foreach { language =>
        (json \ "labels" \ language \ "countryPickerLabels" \ "heading")
          .as[String] shouldBe "Select the country or territory for the address"

        (json \ "labels" \ language \ "countryPickerLabels" \ "countryLabel")
          .as[String] shouldBe "Select country or territory"

        (json \ "labels" \ language \ "countryPickerLabels" \ "submitLabel")
          .as[String] shouldBe "Continue"
        (json \ "labels" \ "en" \ "countryPickerLabels" \ "title")
          .as[String] shouldBe "Select the country or territory for the address"

        (json \ "labels" \ "en" \ "countryPickerLabels" \ "afterHeadingText").toOption shouldBe None
      }
    }

    "omit countryPickerLabels when not configured" in {
      val content = labelContent.copy(countryPickerLabels = None)
      val json    = Json.toJson(content)

      (json \ "countryPickerLabels").toOption shouldBe None

      json.as[AddressLookupLabelContent] shouldBe content
    }

  }

  "SectionConfig format" should {

    "serialize and deserialize correctly" in {

      val model = SectionConfig(
        "callback",
        AddressLookupLabels(en = labelContent, cy = labelContent),
        ConfigBooleanValues(ukMode = true, showOrganisation = false, showSearchAgain = true)
      )

      val json = Json.toJson(model)

      (json \ "callback").as[String]                      shouldBe "callback"
      (json \ "booleans" \ "showSearchAgain").as[Boolean] shouldBe true

      json.as[SectionConfig] shouldBe model
    }

  }

}
