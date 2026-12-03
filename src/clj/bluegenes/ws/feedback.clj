(ns bluegenes.ws.feedback
  "Sends homepage feedback form submissions by email, using authenticated SMTP.
  InterMine's own built-in feedback mailer only supports unauthenticated SMTP,
  which isn't available to us, so we handle this ourselves instead."
  (:require [compojure.core :refer [defroutes POST]]
            [ring.util.http-response :as response]
            [postal.core :as postal]
            [clojure.string :as str]
            [cheshire.core :as json]
            [clj-http.client :as client]
            [config.core :refer [env]]))

(def default-subject "crMDR contact")

(defn entra-config []
  {:tenant-id (:entra-tenant-id env)
   :client-id (:entra-client-id env)
   :client-secret (:entra-client-secret env)
   :email-subject (or (not-empty (:email-subject env)) default-subject)
   :contact-from-email (:contact-from-email env)
   :contact-to-email (:contact-to-email env)})

(defn token-url [tenant-id]
  (str "https://login.microsoftonline.com/" tenant-id "/oauth2/v2.0/token"))

(defn get-token [{:keys [tenant-id client-id client-secret]}]
  (-> (client/post (token-url tenant-id)
                   {:form-params {:grant_type "client_credentials"
                                  :client_id client-id
                                  :client_secret client-secret
                                  :scope "https://graph.microsoft.com/.default"}})
      :body
      (json/parse-string true)
      :access_token))

(defn graph-send-url [contact-from-email]
  (str "https://graph.microsoft.com/v1.0/users/" contact-from-email "/sendMail"))

(defn send-contact-email [{:keys [email feedback]}]
  (let [{:keys [tenant-id client-id client-secret contact-from-email contact-to-email email-subject] :as entra} (entra-config)]
    (cond
      (str/blank? feedback)
      (response/bad-request {:error "Feedback text can't be blank."})

      (or (str/blank? tenant-id) (str/blank? client-id) (str/blank? client-secret) (str/blank? contact-from-email) (str/blank? contact-to-email))
      (do (println "WARNING: ENTRA_TENANT_ID/ENTRA_CLIENT_ID/ENTRA_CLIENT_SECRET/CONTACT_FROM_EMAIL/CONTACT_TO_EMAIL are not fully configured; feedback email not sent.")
          (response/internal-server-error {:error "Email service is not configured."}))

      :else
      (client/post (graph-send-url contact-from-email)
                   {:headers {"Authorization" (str "Bearer " (get-token entra))
                              "Content-Type" "application/json"}
                    :body (json/generate-string
                           {:message
                            (cond-> {:subject email-subject
                                     :body {:contentType "Text"
                                            :content (cond-> feedback
                                                       (not (str/blank? email))
                                                       (str "\n\n---\nSubmitted by: " email))}
                                     :from {:emailAddress
                                            {:address contact-from-email}}
                                     :toRecipients [{:emailAddress
                                                     {:address contact-to-email}}]}
                              (not (str/blank? email)) (assoc :replyTo [{:emailAddress {:address email}}] :ccRecipients [{:emailAddress {:address email}}]))})}))))

(defroutes routes
  (POST "/send" {:keys [params]} (send-contact-email params)))