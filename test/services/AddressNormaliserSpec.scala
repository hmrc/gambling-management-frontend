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

package services

import models.addresslookup.AddressAdjustment.*
import models.addresslookup.{AddressError, AddressFromLookup, NormalisationResult, NormalisedAddress}
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers

// One test per rule from "Agent Address Lookup incompatibilities":
// https://confluence.tools.tax.service.gov.uk/spaces/RBD/pages/1456275656/Agent+Address+Lookup+incompatibilities%C2%A0
class AddressNormaliserSpec extends AnyFreeSpec with Matchers {

  "Removal" - {
    // R1 (spec lists GB, IM, GG and JY; JE is used here as JY is not a country code)
    List(
      "GB" -> "United Kingdom",
      "IM" -> "Isle of Man",
      "GG" -> "Guernsey",
      "JE" -> "Jersey"
    ).foreach { (code, name) =>
      s"UK country code $code removes the country" in {
        AddressNormaliser.normalise(
          AddressFromLookup(None, "1 Old Street", Some("London"), None, None, Some("ZZ1 1ZZ"), Some(code), Some(name))
        ) mustBe Right(
          NormalisationResult(
            NormalisedAddress("1 Old Street", "London", None, None, Some("ZZ1 1ZZ"), None),
            Set.empty
          )
        )
      }
    }

    // R2
    List("Isle of Man", "Guernsey", "Jersey").foreach { town =>
      s"$town as the town is treated as UK and removes the country" in {
        AddressNormaliser.normalise(
          AddressFromLookup(
            None,
            "1 Main Road",
            Some("Line2"),
            Some("Line3"),
            Some(town),
            Some("ZZ1 1ZZ"),
            None,
            Some("United Kingdom")
          )
        ) mustBe Right(
          NormalisationResult(
            NormalisedAddress("1 Main Road", "Line2", Some("Line3"), Some(town), Some("ZZ1 1ZZ"), None),
            Set.empty
          )
        )
      }
    }

    "town must exactly match Isle of Man, Guernsey or Jersey to be treated as UK" in {
      AddressNormaliser.normalise(
        AddressFromLookup(
          None,
          "1 Main Road",
          Some("Line2"),
          Some("New Jersey"),
          None,
          None,
          Some("US"),
          Some("United States")
        )
      ) mustBe Right(
        NormalisationResult(
          NormalisedAddress("1 Main Road", "Line2", Some("New Jersey"), None, None, Some("United States")),
          Set.empty
        )
      )
    }
  }

  "Truncation" - {
    // T2
    "lines 1 and 2 are cut to 27 characters" in {
      AddressNormaliser.normalise(
        AddressFromLookup(
          None,
          "THE GEORGE ALE & COFFEE HOUSE",
          Some("Unit 32 Departure Level,Terminal Fi"),
          Some("London Heathrow Airport"),
          Some("Hounslow"),
          Some("TW6 2GA"),
          Some("GB"),
          Some("United Kingdom")
        )
      ) mustBe Right(
        NormalisationResult(
          NormalisedAddress(
            "THE GEORGE ALE & COFFEE HOU",
            "Unit 32 Departure Level,Ter",
            Some("London Heathrow Airport"),
            Some("Hounslow"),
            Some("TW6 2GA"),
            None
          ),
          Set.empty
        )
      )
    }

    // T2
    "line 3 is cut to 27 characters" in {
      AddressNormaliser.normalise(
        AddressFromLookup(
          None,
          "Unit 1",
          Some("10 Mill Road"),
          Some("Wiggenhall St. Mary Magdalen"),
          Some("King's Lynn"),
          Some("PE34 3BZ"),
          Some("GB"),
          Some("United Kingdom")
        )
      ) mustBe Right(
        NormalisationResult(
          NormalisedAddress(
            "Unit 1",
            "10 Mill Road",
            Some("Wiggenhall St. Mary Magdale"),
            Some("King's Lynn"),
            Some("PE34 3BZ"),
            None
          ),
          Set.empty
        )
      )
    }

    // T3
    "line 4 is cut to 18 characters" in {
      AddressNormaliser.normalise(
        AddressFromLookup(
          None,
          "Flat 1",
          Some("Menai House"),
          Some("Ffordd Caergybi"),
          Some("Llanfairpwllgwyngyll"),
          Some("LL61 5YJ"),
          Some("GB"),
          Some("United Kingdom")
        )
      ) mustBe Right(
        NormalisationResult(
          NormalisedAddress(
            "Flat 1",
            "Menai House",
            Some("Ffordd Caergybi"),
            Some("Llanfairpwllgwyngy"),
            Some("LL61 5YJ"),
            None
          ),
          Set.empty
        )
      )
    }

    "postcode longer than a UK postcode is invalid" in {
      AddressNormaliser.normalise(
        AddressFromLookup(
          None,
          "1 Old Street",
          Some("London"),
          None,
          None,
          Some("ABCDEFGHIJKLMNOPQRSTUVWXYZ"),
          Some("GB"),
          Some("United Kingdom")
        )
      ) mustBe Left(AddressError.InvalidAddress)
    }

    // T4
    List(
      ("GS", "South Georgia and South Sandwich Islands", "South Georgia and"),
      ("BQ", "Bonaire, Sint Eustatius and Saba", "Bonaire Sint Eusta")
    ).foreach { (code, name, truncated) =>
      s"country $name is cut to 18 characters" in {
        AddressNormaliser.normalise(
          AddressFromLookup(None, "1 Main Road", Some("Line2"), None, None, None, Some(code), Some(name))
        ) mustBe Right(
          NormalisationResult(
            NormalisedAddress("1 Main Road", "Line2", None, None, None, Some(truncated)),
            Set(CountryTruncated)
          )
        )
      }
    }
  }

  "Sanitisation" - {
    // S2
    """lines 1-4 keep letters, digits, space and , . / & ' " -""" in {
      AddressNormaliser.normalise(
        AddressFromLookup(
          None,
          """1/2, St. John's "A"\B-C&D""",
          Some("Line2"),
          Some("Line3"),
          Some("Line4"),
          Some("ZZ1 1ZZ"),
          Some("GB"),
          Some("United Kingdom")
        )
      ) mustBe Right(
        NormalisationResult(
          NormalisedAddress(
            """1/2, St. John's "A"B-C&D""",
            "Line2",
            Some("Line3"),
            Some("Line4"),
            Some("ZZ1 1ZZ"),
            None
          ),
          Set.empty
        )
      )
    }

    // S2
    "lines 1-4 have every other character removed" in {
      AddressNormaliser.normalise(
        AddressFromLookup(
          None,
          "1 Old @#$%*+=?!~` Street",
          Some("Li(){}[]ne2"),
          Some("Li<>;:_ne3"),
          Some("Li@ne4"),
          Some("ZZ1 1ZZ"),
          Some("GB"),
          Some("United Kingdom")
        )
      ) mustBe Right(
        NormalisationResult(
          NormalisedAddress(
            "1 Old  Street",
            "Line2",
            Some("Line3"),
            Some("Line4"),
            Some("ZZ1 1ZZ"),
            None
          ),
          Set.empty
        )
      )
    }

    // S2 "also apply to non-UK postcode" (the postcode then moves to line 2, M4)
    "non-UK postcode has invalid characters removed" in {
      AddressNormaliser.normalise(
        AddressFromLookup(None, "1 Main Road", None, None, None, Some("ZZ1@ 1ZZ"), Some("FR"), Some("France"))
      ) mustBe Right(
        NormalisationResult(
          NormalisedAddress("1 Main Road", "ZZ1 1ZZ", None, None, None, Some("France")),
          Set.empty
        )
      )
    }

    // S2 "before that, Welsh chars will be mapped to English chars"
    "lines 1-4 have Welsh characters mapped before sanitising" in {
      AddressNormaliser.normalise(
        AddressFromLookup(
          None,
          "Tŷ Mawr",
          Some("Ffordd Caergybi"),
          Some("Llanfairpwll"),
          Some("Ynys Môn"),
          Some("LL61 5YJ"),
          Some("GB"),
          Some("United Kingdom")
        )
      ) mustBe Right(
        NormalisationResult(
          NormalisedAddress(
            "Ty Mawr",
            "Ffordd Caergybi",
            Some("Llanfairpwll"),
            Some("Ynys Mon"),
            Some("LL61 5YJ"),
            None
          ),
          Set.empty
        )
      )
    }

    // S3
    List(
      ("EH", "Western Sahara*", "Western Sahara"),
      ("BS", "Bahamas (the)", "Bahamas")
    ).foreach { (code, name, sanitised) =>
      s"country $name is sanitised to $sanitised" in {
        AddressNormaliser.normalise(
          AddressFromLookup(None, "1 Main Road", Some("Line2"), None, None, None, Some(code), Some(name))
        ) mustBe Right(
          NormalisationResult(
            NormalisedAddress("1 Main Road", "Line2", None, None, None, Some(sanitised)),
            Set.empty
          )
        )
      }
    }

    // S4 (triggers ERR-ADLK)
    "all special characters leaves line 1 blank and no line 2, so the address is invalid" in {
      AddressNormaliser.normalise(
        AddressFromLookup(
          None,
          "@#$%*+=?!~",
          None,
          None,
          Some("@#$%*+=?!~"),
          Some("@#$%*+=?!~"),
          Some("FR"),
          Some("France")
        )
      ) mustBe Left(AddressError.InvalidAddress)
    }

    // S2 then line 1 refilled: line 1 sanitised to nothing, so the remaining lines move up
    "line 1 of only special characters is replaced by the next line" in {
      AddressNormaliser.normalise(
        AddressFromLookup(
          None,
          "@#$%*+=?!~",
          Some("Line2"),
          Some("Line3"),
          None,
          Some("ZZ1 1ZZ"),
          Some("GB"),
          Some("United Kingdom")
        )
      ) mustBe Right(
        NormalisationResult(
          NormalisedAddress("Line2", "Line3", None, None, Some("ZZ1 1ZZ"), None),
          Set.empty
        )
      )
    }

    "only one line left after normalising is invalid" in {
      AddressNormaliser.normalise(
        AddressFromLookup(
          None,
          "@#$%*+=?!~",
          Some("Line2"),
          None,
          None,
          Some("ZZ1 1ZZ"),
          Some("GB"),
          Some("United Kingdom")
        )
      ) mustBe Left(AddressError.InvalidAddress)
    }

    // S5
    List(
      ("IS", "Gwlad yr Iâ", "Gwlad yr Ia"),
      ("RE", "Réunion", "Reunion"),
      ("BL", "St Barthélemy", "St Barthelemy"),
      ("UA", "Wcráin", "Wcrain")
    ).foreach { (code, welsh, english) =>
      s"Welsh country $welsh is mapped to $english" in {
        AddressNormaliser.normalise(
          AddressFromLookup(None, "1 Main Road", Some("Line2"), None, None, None, Some(code), Some(welsh))
        ) mustBe Right(
          NormalisationResult(
            NormalisedAddress("1 Main Road", "Line2", None, None, None, Some(english)),
            Set.empty
          )
        )
      }
    }
  }

  "Mapping" - {
    // M1
    "organisation is removed" in {
      AddressNormaliser.normalise(
        AddressFromLookup(
          Some("HARD YARDS SPORTS LTD"),
          "The Core",
          Some("Bath Lane"),
          Some("Newcastle upon Tyne"),
          None,
          Some("NE4 5TF"),
          Some("GB"),
          Some("United Kingdom")
        )
      ) mustBe Right(
        NormalisationResult(
          NormalisedAddress("The Core", "Bath Lane", Some("Newcastle upon Tyne"), None, Some("NE4 5TF"), None),
          Set(OrganisationRemoved)
        )
      )
    }

    // M2
    "UK line 2 empty, line 3 empty, line 4 filled: line 4 moves to line 2" in {
      AddressNormaliser.normalise(
        AddressFromLookup(None, "Line1", None, None, Some("line4"), Some("ZZ1 1ZZ"), Some("GB"), Some("United Kingdom"))
      ) mustBe Right(
        NormalisationResult(NormalisedAddress("Line1", "line4", None, None, Some("ZZ1 1ZZ"), None), Set.empty)
      )
    }

    // M2
    "UK line 2 empty, lines 3 and 4 filled: they move to lines 2 and 3" in {
      AddressNormaliser.normalise(
        AddressFromLookup(
          None,
          "Line1",
          None,
          Some("line3"),
          Some("line4"),
          Some("ZZ1 1ZZ"),
          Some("GB"),
          Some("United Kingdom")
        )
      ) mustBe Right(
        NormalisationResult(
          NormalisedAddress("Line1", "line3", Some("line4"), None, Some("ZZ1 1ZZ"), None),
          Set.empty
        )
      )
    }

    // M3 has no rule yet ("If we can find an example of this being possible...")

    // M4
    "non-UK postcode moves into the first free line" - {
      def france(line2: Option[String], line3: Option[String], line4: Option[String]) =
        AddressFromLookup(None, "Line1", line2, line3, line4, Some("ZZ1 1ZZ"), Some("FR"), Some("France"))

      "lines 2, 3, 4 empty -> postcode to line 2" in {
        AddressNormaliser.normalise(france(None, None, None)) mustBe Right(
          NormalisationResult(NormalisedAddress("Line1", "ZZ1 1ZZ", None, None, None, Some("France")), Set.empty)
        )
      }

      "line 2 filled -> postcode to line 3" in {
        AddressNormaliser.normalise(france(Some("Line2"), None, None)) mustBe Right(
          NormalisationResult(
            NormalisedAddress("Line1", "Line2", Some("ZZ1 1ZZ"), None, None, Some("France")),
            Set.empty
          )
        )
      }

      "lines 2 and 3 filled -> postcode to line 4" in {
        AddressNormaliser.normalise(france(Some("Line2"), Some("Line3"), None)) mustBe Right(
          NormalisationResult(
            NormalisedAddress("Line1", "Line2", Some("Line3"), Some("ZZ1 1ZZ"), None, Some("France")),
            Set.empty
          )
        )
      }

      "only line 3 filled -> line 3 to line 2, postcode to line 3" in {
        AddressNormaliser.normalise(france(None, Some("Line3"), None)) mustBe Right(
          NormalisationResult(
            NormalisedAddress("Line1", "Line3", Some("ZZ1 1ZZ"), None, None, Some("France")),
            Set.empty
          )
        )
      }

      "only line 4 filled -> line 4 to line 2, postcode to line 3" in {
        AddressNormaliser.normalise(france(None, None, Some("Line4"))) mustBe Right(
          NormalisationResult(
            NormalisedAddress("Line1", "Line4", Some("ZZ1 1ZZ"), None, None, Some("France")),
            Set.empty
          )
        )
      }

      "lines 3 and 4 filled -> both move up, postcode to line 4" in {
        AddressNormaliser.normalise(france(None, Some("Line3"), Some("Line4"))) mustBe Right(
          NormalisationResult(
            NormalisedAddress("Line1", "Line3", Some("Line4"), Some("ZZ1 1ZZ"), None, Some("France")),
            Set.empty
          )
        )
      }

      "lines 2 and 4 filled -> line 4 to line 3, postcode to line 4" in {
        AddressNormaliser.normalise(france(Some("Line2"), None, Some("Line4"))) mustBe Right(
          NormalisationResult(
            NormalisedAddress("Line1", "Line2", Some("Line4"), Some("ZZ1 1ZZ"), None, Some("France")),
            Set.empty
          )
        )
      }
    }

    // M5
    "non-UK postcode is deleted when lines 2-4 are full" in {
      AddressNormaliser.normalise(
        AddressFromLookup(
          None,
          "1  Street",
          Some("LINE2-"),
          Some("LINE3-"),
          Some("LINE4-"),
          Some("ZZ1 1ZZ"),
          Some("FR"),
          Some("France")
        )
      ) mustBe Right(
        NormalisationResult(
          NormalisedAddress("1  Street", "LINE2-", Some("LINE3-"), Some("LINE4-"), None, Some("France")),
          Set(NonUkPostcodeRemoved)
        )
      )
    }
  }

  "Combined rules: truncation happens after sanitisation and after lines are moved up" - {
    "S2 then T2: line 1 is sanitised before it is cut to 27 characters" in {
      AddressNormaliser.normalise(
        AddressFromLookup(
          None,
          "THE GEORGE ALE & COFFEE H*O*U*S*E",
          Some("London Heathrow Airport"),
          None,
          None,
          Some("TW6 2GA"),
          Some("GB"),
          Some("United Kingdom")
        )
      ) mustBe Right(
        NormalisationResult(
          NormalisedAddress(
            "THE GEORGE ALE & COFFEE HOU",
            "London Heathrow Airport",
            None,
            None,
            Some("TW6 2GA"),
            None
          ),
          Set.empty
        )
      )
    }

    "M2 then T2: UK line 4 moves up to line 2 before it is cut, so it gets the 27 limit" in {
      AddressNormaliser.normalise(
        AddressFromLookup(
          None,
          "10 Mill Road",
          None,
          None,
          Some("Wiggenhall St. Mary Magdalen"),
          Some("PE34 3BZ"),
          Some("GB"),
          Some("United Kingdom")
        )
      ) mustBe Right(
        NormalisationResult(
          NormalisedAddress("10 Mill Road", "Wiggenhall St. Mary Magdale", None, None, Some("PE34 3BZ"), None),
          Set.empty
        )
      )
    }

    "M4 then T2: non-UK line 4 moves up to line 2 before it is cut, so it gets the 27 limit" in {
      AddressNormaliser.normalise(
        AddressFromLookup(
          None,
          "1 Main Road",
          None,
          None,
          Some("LINE4-ABCDEFGHIJKLMNOPQRSTUV"),
          Some("ZZ1 1ZZ"),
          Some("FR"),
          Some("France")
        )
      ) mustBe Right(
        NormalisationResult(
          NormalisedAddress(
            "1 Main Road",
            "LINE4-ABCDEFGHIJKLMNOPQRSTU",
            Some("ZZ1 1ZZ"),
            None,
            None,
            Some("France")
          ),
          Set.empty
        )
      )
    }

    "S3 then T4: country Cocos (Keeling) Islands (the) is sanitised before it is cut to 18 characters" in {
      AddressNormaliser.normalise(
        AddressFromLookup(
          None,
          "1 Main Road",
          Some("Line2"),
          None,
          None,
          None,
          Some("CC"),
          Some("Cocos (Keeling) Islands (the)")
        )
      ) mustBe Right(
        NormalisationResult(
          NormalisedAddress("1 Main Road", "Line2", None, None, None, Some("Cocos Keeling Isla")),
          Set(CountryTruncated)
        )
      )
    }

    "S5 then T4: Welsh country Mân-ynysoedd pellennig yr Unol Daleithiau is mapped and cut to 18 characters" in {
      AddressNormaliser.normalise(
        AddressFromLookup(
          None,
          "1 Main Road",
          Some("Line2"),
          None,
          None,
          None,
          Some("UM"),
          Some("Mân-ynysoedd pellennig yr Unol Daleithiau")
        )
      ) mustBe Right(
        NormalisationResult(
          NormalisedAddress("1 Main Road", "Line2", None, None, None, Some("Manynysoedd pellen")),
          Set(CountryTruncated)
        )
      )
    }

    "M1, T4 and M5: organisation removed, country cut and postcode deleted are all reported" in {
      AddressNormaliser.normalise(
        AddressFromLookup(
          Some("org name"),
          "1 Main Road",
          Some("LINE2-"),
          Some("LINE3-"),
          Some("LINE4-"),
          Some("ZZ1 1ZZ"),
          Some("GS"),
          Some("South Georgia and South Sandwich Islands")
        )
      ) mustBe Right(
        NormalisationResult(
          NormalisedAddress(
            "1 Main Road",
            "LINE2-",
            Some("LINE3-"),
            Some("LINE4-"),
            None,
            Some("South Georgia and")
          ),
          Set(OrganisationRemoved, CountryTruncated, NonUkPostcodeRemoved)
        )
      )
    }
  }

  "Postcode and country format" - {
    def uk(postcode: String) =
      AddressFromLookup(
        None,
        "1 Old Street",
        Some("London"),
        None,
        None,
        Some(postcode),
        Some("GB"),
        Some("United Kingdom")
      )

    List("sw1a1aa" -> "SW1A 1AA", "M1  1AA" -> "M1 1AA", " ec1a 1bb " -> "EC1A 1BB").foreach { (raw, formatted) =>
      s"UK postcode '$raw' is formatted as $formatted" in {
        AddressNormaliser.normalise(uk(raw)) mustBe Right(
          NormalisationResult(NormalisedAddress("1 Old Street", "London", None, None, Some(formatted), None), Set.empty)
        )
      }
    }

    List("M1.1AA", "12345", "1AA 1AA").foreach { raw =>
      s"UK postcode '$raw' that isn't a UK format is invalid" in {
        AddressNormaliser.normalise(uk(raw)) mustBe Left(AddressError.InvalidAddress)
      }
    }

    "country keeps only letters, digits and spaces" in {
      AddressNormaliser.normalise(
        AddressFromLookup(None, "1 Main Road", Some("Line2"), None, None, None, Some("GW"), Some("Guinea-Bissau"))
      ) mustBe Right(
        NormalisationResult(
          NormalisedAddress("1 Main Road", "Line2", None, None, None, Some("GuineaBissau")),
          Set.empty
        )
      )
    }
  }
}
