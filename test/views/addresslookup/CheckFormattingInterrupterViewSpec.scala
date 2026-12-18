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

package views.addresslookup

import base.SpecBase
import models.NormalMode
import models.addresslookup.AddressFromLookup
import org.jsoup.Jsoup
import play.api.i18n.{Messages, MessagesApi}
import play.api.mvc.Request
import play.api.test.FakeRequest
import views.html.addresslookup.CheckFormattingInterrupterView

class CheckFormattingInterrupterViewSpec extends SpecBase {

  "CheckFormattingInterrupterView" - {

    "must render the page with the correct title, heading and body text" in new Setup {
      val doc = Jsoup.parse(view(address, NormalMode).body)

      doc.title     must startWith(
        s"${messages("checkAddressFormat.title")} - ${messages("checkAddressFormat.section")} - "
      )
      doc.select("h1").text() mustEqual messages("checkAddressFormat.heading")
      doc.body.text must include(messages("checkAddressFormat.p1"))
    }

    "must show each address line that is present, in order" in new Setup {
      val doc = Jsoup.parse(view(address, NormalMode).body)

      doc.select("#formatted-address").html().split("<br>").map(_.trim).toSeq mustEqual
        Seq("36 Marine Parade", "Great Yarmouth", "NR30 2EJ")
    }

    "must escape address content" in new Setup {
      val doc = Jsoup.parse(view(address.copy(address1 = "<b>1</b> Street"), NormalMode).body)

      doc.select("#formatted-address b").size() mustBe 0
      doc.select("#formatted-address").text() must include("<b>1</b> Street")
    }

    "must render the start again link to the address lookup journey" in new Setup {
      val doc  = Jsoup.parse(view(address, NormalMode).body)
      val link = doc.select("#start-again")

      link.text() mustEqual messages("checkAddressFormat.startAgain.link")
      link.attr("href") mustEqual controllers.addresslookup.routes.AddressLookupController.initialise().url
      doc.body.text must include(messages("checkAddressFormat.startAgain.text"))
    }

    "must render a submit button posting to the interrupter" in new Setup {
      val doc = Jsoup.parse(view(address, NormalMode).body)

      doc.select(".govuk-button").text() mustEqual messages("checkAddressFormat.submit")
      doc.select("form").attr("action") mustEqual
        controllers.addresslookup.routes.CheckFormattingInterrupterController.onSubmit().url
    }
  }

  trait Setup {
    val app  = applicationBuilder().build()
    val view = app.injector.instanceOf[CheckFormattingInterrupterView]

    val address = AddressFromLookup(
      organisation = None,
      address1 = "36 Marine Parade",
      address2 = Some("Great Yarmouth"),
      address3 = None,
      address4 = None,
      postcode = Some("NR30 2EJ"),
      country = None,
      countryName = None
    )

    implicit val request: Request[?] = FakeRequest()
    implicit val messages: Messages  = app.injector.instanceOf[MessagesApi].preferred(request)
  }
}
