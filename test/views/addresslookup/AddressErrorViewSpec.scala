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
import org.jsoup.Jsoup
import play.api.i18n.{Messages, MessagesApi}
import play.api.mvc.Request
import play.api.test.FakeRequest
import views.html.addresslookup.AddressErrorView

class AddressErrorViewSpec extends SpecBase {

  "AddressErrorView" - {

    "must render the title, heading, body text and enter again link" in {
      val app                          = applicationBuilder().build()
      val view                         = app.injector.instanceOf[AddressErrorView]
      implicit val request: Request[?] = FakeRequest()
      implicit val messages: Messages  = app.injector.instanceOf[MessagesApi].preferred(request)

      val doc        = Jsoup.parse(view().body)
      val enterAgain = controllers.addresslookup.routes.AddressLookupController.initialise().url
      val link       = doc.select(s"""main a[href="$enterAgain"]""")

      doc.title     must startWith(s"${messages("addressError.title")} - ${messages("addressError.section")} - ")
      doc.select("h1").text() mustEqual messages("addressError.heading")
      doc.body.text must include(messages("addressError.p1"))
      link.text() mustEqual messages("addressError.enterAgain")
    }
  }
}
