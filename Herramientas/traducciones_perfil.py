# Traducciones de "Mis datos": buscador de contactos, tarjeta de contacto, Salud y Health Connect. Orden: fr, de, it, pt, ru.
# Igual en TravelsERD y Travels2World (cada una ignora los textos de la otra); traducciones.py las añade a las demás.

_ADD_TAIL = {
    "fr": "Ajoutez-en autant que nécessaire (nous en recommandons au moins 5) : tapez une partie du nom ou du numéro et cochez-en plusieurs à la fois.",
    "de": "Fügen Sie so viele hinzu, wie Sie brauchen (wir empfehlen mindestens 5): Geben Sie einen Teil des Namens oder der Nummer ein und markieren Sie mehrere auf einmal.",
    "it": "Aggiungine quanti ne servono (ne consigliamo almeno 5): scrivi parte del nome o del numero e selezionane più di uno insieme.",
    "pt": "Adicione quantos precisar (recomendamos pelo menos 5): digite parte do nome ou do número e marque vários de uma vez.",
    "ru": "Добавьте сколько нужно (рекомендуем не меньше 5): введите часть имени или номера и отметьте сразу несколько.",
}
_SWIPE = {"fr": "Touchez-en un pour le modifier ou balayez pour le supprimer.", "de": "Tippen Sie auf einen, um ihn zu ändern, oder wischen Sie, um ihn zu löschen.",
          "it": "Tocca un contatto per modificarlo o scorri per eliminarlo.", "pt": "Toque em um para alterá-lo ou deslize para apagá-lo.",
          "ru": "Нажмите на контакт, чтобы изменить его, или смахните, чтобы удалить."}
_TAP = {"fr": "Touchez-en un pour le modifier ou le supprimer.", "de": "Tippen Sie auf einen, um ihn zu ändern oder zu löschen.",
        "it": "Tocca un contatto per modificarlo o eliminarlo.", "pt": "Toque em um para alterá-lo ou apagá-lo.", "ru": "Нажмите на контакт, чтобы изменить или удалить его."}
_DEST = {"fr": "Les numéros d'urgence de votre destination sont dans Réglages.", "de": "Die Notrufnummern Ihres Reiseziels finden Sie in den Einstellungen.",
         "it": "I numeri di emergenza della tua destinazione sono in Impostazioni.", "pt": "Os números de emergência do seu destino estão em Ajustes.",
         "ru": "Экстренные номера вашего направления — в Настройках."}
_RD = {"fr": "En RD, pour les urgences, composez le 911.", "de": "In der DR wählen Sie im Notfall die 911.", "it": "Nella RD, per le emergenze chiama il 911.",
       "pt": "Na RD, para emergências ligue 911.", "ru": "В Доминикане в экстренных случаях звоните 911."}
L = ["fr", "de", "it", "pt", "ru"]


def _join(*parts):
    return [" ".join(p[l] for p in parts) for l in L]


def _hc(app):
    return {
        f"{app} and Health Connect": [f"{app} et Health Connect", f"{app} und Health Connect", f"{app} e Health Connect", f"{app} e Health Connect", f"{app} и Health Connect"],
        f"{app} reads your latest height and weight only when you tap “From Health Connect” in My info, to put them in your trip health details.": [
            f"{app} lit votre taille et votre poids les plus récents uniquement lorsque vous touchez « Depuis Health Connect » dans Mes infos, pour les ajouter à vos données de santé du voyage.",
            f"{app} liest Ihre aktuelle Größe und Ihr Gewicht nur, wenn Sie in „Meine Daten“ auf „Aus Health Connect“ tippen, um sie in Ihre Gesundheitsdaten für die Reise einzutragen.",
            f"{app} legge altezza e peso più recenti solo quando tocchi «Da Health Connect» in I miei dati, per inserirli nei dati sanitari del viaggio.",
            f"{app} lê sua altura e seu peso mais recentes só quando você toca em “Do Health Connect” em Meus dados, para colocá-los nos seus dados de saúde da viagem.",
            f"{app} считывает ваш последний рост и вес только когда вы нажимаете «Из Health Connect» в разделе «Мои данные», чтобы добавить их в медицинские данные поездки.",
        ],
        f"The data is stored only on this phone. {app} doesn't write to Health Connect, has no servers and doesn't send your data to anyone.": [
            f"Les données sont enregistrées uniquement sur ce téléphone. {app} n'écrit pas dans Health Connect, n'a pas de serveurs et n'envoie vos données à personne.",
            f"Die Daten werden nur auf diesem Telefon gespeichert. {app} schreibt nicht in Health Connect, hat keine Server und sendet Ihre Daten an niemanden.",
            f"I dati vengono salvati solo su questo telefono. {app} non scrive in Health Connect, non ha server e non invia i tuoi dati a nessuno.",
            f"Os dados ficam salvos só neste telefone. {app} não grava no Health Connect, não tem servidores e não envia seus dados a ninguém.",
            f"Данные хранятся только на этом телефоне. {app} не записывает в Health Connect, не имеет серверов и никому не передаёт ваши данные.",
        ],
    }


PERFIL = {
"Emergency contacts added from your relatives: {0}.": ["Contacts d'urgence ajoutés depuis vos proches : {0}.", "Notfallkontakte aus Ihren Angehörigen hinzugefügt: {0}.",
    "Contatti di emergenza aggiunti dai tuoi familiari: {0}.", "Contatos de emergência adicionados a partir dos seus familiares: {0}.", "Добавлены экстренные контакты из ваших родственников: {0}."],
"address": ["adresse", "Adresse", "indirizzo", "endereço", "адрес"],
"country": ["pays", "Land", "paese", "país", "страна"],
"The Health app didn't respond. Please try again.": ["L'app Santé n'a pas répondu. Réessayez.", "Die Health-App hat nicht geantwortet. Bitte versuchen Sie es erneut.",
    "L'app Salute non ha risposto. Riprova.", "O app Saúde não respondeu. Tente de novo.", "Приложение «Здоровье» не ответило. Попробуйте ещё раз."],
"sex": ["sexe", "Geschlecht", "sesso", "sexo", "пол"],
"wheelchair": ["fauteuil roulant", "Rollstuhl", "sedia a rotelle", "cadeira de rodas", "инвалидная коляска"],
"Uses a wheelchair": ["Utilise un fauteuil roulant", "Nutzt einen Rollstuhl", "Usa la sedia a rotelle", "Usa cadeira de rodas", "Пользуется инвалидной коляской"],
"height": ["taille", "Größe", "altezza", "altura", "рост"],
"weight": ["poids", "Gewicht", "peso", "peso", "вес"],
"medications": ["médicaments", "Medikamente", "farmaci", "medicamentos", "лекарства"],
"Health didn't share any data. Check that Health › your photo › Health Details has your data, and that the app has access (Health › Sharing › Apps).": [
    "Santé n'a partagé aucune donnée. Vérifiez que Santé › votre photo › Détails de santé contient vos données et que l'app y a accès (Santé › Partage › Apps).",
    "Health hat keine Daten geteilt. Prüfen Sie, ob unter Health › Ihr Foto › Gesundheitsdetails Ihre Daten stehen und die App Zugriff hat (Health › Teilen › Apps).",
    "Salute non ha condiviso dati. Controlla che in Salute › la tua foto › Dettagli sanitari ci siano i tuoi dati e che l'app abbia accesso (Salute › Condivisione › App).",
    "O Saúde não compartilhou dados. Verifique se em Saúde › sua foto › Detalhes de Saúde estão seus dados e se o app tem acesso (Saúde › Compartilhamento › Apps).",
    "«Здоровье» не передало данных. Проверьте, что в «Здоровье» › ваше фото › «Данные о здоровье» есть ваши данные и у приложения есть доступ («Здоровье» › «Доступ» › «Приложения»)."],
"Female": ["Féminin", "Weiblich", "Femminile", "Feminino", "Женский"],
"Male": ["Masculin", "Männlich", "Maschile", "Masculino", "Мужской"],
"Other": ["Autre", "Andere", "Altro", "Outro", "Другой"],
"Name or number": ["Nom ou numéro", "Name oder Nummer", "Nome o numero", "Nome ou número", "Имя или номер"],
"Search my contacts": ["Chercher dans mes contacts", "In meinen Kontakten suchen", "Cerca nei miei contatti", "Buscar nos meus contatos", "Искать в моих контактах"],
"Add as many as you need (we recommend at least 5): type part of the name or number and tick several at once. Tap one to change it or swipe to delete it. Your destination's emergency numbers are in Settings.": _join(_ADD_TAIL, _SWIPE, _DEST),
"Add as many as you need (we recommend at least 5): type part of the name or number and tick several at once. Tap one to change or delete it. Your destination's emergency numbers are in Settings.": _join(_ADD_TAIL, _TAP, _DEST),
"Add as many as you need (we recommend at least 5): type part of the name or number and tick several at once. Tap one to change it or swipe to delete it. In the DR, dial 911 for emergencies.": _join(_ADD_TAIL, _SWIPE, _RD),
"Add as many as you need (we recommend at least 5): type part of the name or number and tick several at once. Tap one to change or delete it. In the DR, dial 911 for emergencies.": _join(_ADD_TAIL, _TAP, _RD),
"Find my card": ["Chercher ma fiche", "Meine Karte suchen", "Cerca la mia scheda", "Buscar meu cartão", "Найти мою карточку"],
"Find your own card in your contacts to fill in your name, phone, email, birthday, address and photo.": [
    "Cherchez votre propre fiche dans vos contacts pour remplir votre nom, téléphone, e-mail, anniversaire, adresse et photo.",
    "Suchen Sie Ihre eigene Karte in Ihren Kontakten, um Name, Telefon, E-Mail, Geburtstag, Adresse und Foto auszufüllen.",
    "Cerca la tua scheda tra i contatti per compilare nome, telefono, e-mail, compleanno, indirizzo e foto.",
    "Busque seu próprio cartão nos seus contatos para preencher nome, telefone, e-mail, aniversário, endereço e foto.",
    "Найдите свою карточку в контактах, чтобы заполнить имя, телефон, e-mail, день рождения, адрес и фото."],
"Find my contact card": ["Chercher ma fiche de contact", "Meine Kontaktkarte suchen", "Cerca la mia scheda contatto", "Buscar meu cartão de contato", "Найти мою карточку контакта"],
"Reading the Health app…": ["Lecture de l'app Santé…", "Health-App wird gelesen…", "Lettura dell'app Salute…", "Lendo o app Saúde…", "Чтение приложения «Здоровье»…"],
"From Health: your date of birth, sex, blood type, height, weight and medications. From your card: name, phone, email, birthday, address and photo, and the relatives on your card become emergency contacts. If a detail is in both, Health's is used. Allergies in your Medical ID can't be read by other apps: copy them by hand.": [
    "Depuis Santé : date de naissance, sexe, groupe sanguin, taille, poids et médicaments. Depuis votre fiche : nom, téléphone, e-mail, anniversaire, adresse et photo, et les proches de votre fiche deviennent des contacts d'urgence. Si une donnée est aux deux endroits, celle de Santé est utilisée. Les allergies de votre fiche médicale ne peuvent pas être lues par d'autres apps : copiez-les à la main.",
    "Aus Health: Geburtsdatum, Geschlecht, Blutgruppe, Größe, Gewicht und Medikamente. Aus Ihrer Karte: Name, Telefon, E-Mail, Geburtstag, Adresse und Foto, und die Angehörigen auf Ihrer Karte werden Notfallkontakte. Steht ein Wert in beiden, wird der aus Health verwendet. Allergien in Ihrem Notfallpass können andere Apps nicht lesen: Übertragen Sie sie von Hand.",
    "Da Salute: data di nascita, sesso, gruppo sanguigno, altezza, peso e farmaci. Dalla tua scheda: nome, telefono, e-mail, compleanno, indirizzo e foto, e i familiari della scheda diventano contatti di emergenza. Se un dato è in entrambi, si usa quello di Salute. Le allergie della tua cartella clinica non possono essere lette da altre app: copiale a mano.",
    "Do Saúde: data de nascimento, sexo, tipo sanguíneo, altura, peso e medicamentos. Do seu cartão: nome, telefone, e-mail, aniversário, endereço e foto, e os familiares do cartão viram contatos de emergência. Se um dado está nos dois, usa-se o do Saúde. As alergias da sua Ficha Médica não podem ser lidas por outros apps: copie-as à mão.",
    "Из «Здоровья»: дата рождения, пол, группа крови, рост, вес и лекарства. Из вашей карточки: имя, телефон, e-mail, день рождения, адрес и фото, а родственники из карточки становятся экстренными контактами. Если данные есть в обоих, используются данные «Здоровья». Аллергии из Медкарты другие приложения прочитать не могут: перепишите их вручную."],
"Name, phone, email, birthday, address and photo are copied from “My Card” in Contacts, and the relatives on your card become emergency contacts.": [
    "Le nom, le téléphone, l'e-mail, l'anniversaire, l'adresse et la photo sont copiés depuis « Ma fiche » dans Contacts, et les proches de votre fiche deviennent des contacts d'urgence.",
    "Name, Telefon, E-Mail, Geburtstag, Adresse und Foto werden aus „Meine Karte“ in Kontakte übernommen, und die Angehörigen auf Ihrer Karte werden Notfallkontakte.",
    "Nome, telefono, e-mail, compleanno, indirizzo e foto vengono copiati da «La mia scheda» in Contatti, e i familiari della scheda diventano contatti di emergenza.",
    "Nome, telefone, e-mail, aniversário, endereço e foto são copiados de “Meu Cartão” em Contatos, e os familiares do cartão viram contatos de emergência.",
    "Имя, телефон, e-mail, день рождения, адрес и фото копируются из «Моей карточки» в Контактах, а родственники из карточки становятся экстренными контактами."],
"Sex": ["Sexe", "Geschlecht", "Sesso", "Sexo", "Пол"],
"Height": ["Taille", "Größe", "Altezza", "Altura", "Рост"],
"Weight": ["Poids", "Gewicht", "Peso", "Peso", "Вес"],
"Medical conditions": ["Problèmes de santé", "Erkrankungen", "Patologie", "Condições médicas", "Заболевания"],
"Already on your list": ["Déjà dans votre liste", "Schon in Ihrer Liste", "Già nella tua lista", "Já está na sua lista", "Уже в вашем списке"],
"Your phone has no personal profile with details. Use “Find my card” or fill it in in the Contacts app.": [
    "Votre téléphone n'a pas de profil personnel avec des données. Utilisez « Chercher ma fiche » ou complétez-le dans l'app Contacts.",
    "Ihr Telefon hat kein eigenes Profil mit Daten. Nutzen Sie „Meine Karte suchen“ oder füllen Sie es in der Kontakte-App aus.",
    "Il telefono non ha un profilo personale con dati. Usa «Cerca la mia scheda» o compilalo nell'app Contatti.",
    "Seu telefone não tem um perfil próprio com dados. Use “Buscar meu cartão” ou preencha-o no app Contatos.",
    "На телефоне нет личного профиля с данными. Используйте «Найти мою карточку» или заполните его в приложении «Контакты»."],
"Find my card in Contacts": ["Chercher ma fiche dans Contacts", "Meine Karte in Kontakte suchen", "Cerca la mia scheda in Contatti", "Buscar meu cartão em Contatos", "Найти мою карточку в Контактах"],
"From Health Connect": ["Depuis Health Connect", "Aus Health Connect", "Da Health Connect", "Do Health Connect", "Из Health Connect"],
"Reading Health Connect…": ["Lecture de Health Connect…", "Health Connect wird gelesen…", "Lettura di Health Connect…", "Lendo o Health Connect…", "Чтение Health Connect…"],
"Name, phone, email, birthday, address and photo are copied from your card, and the relatives on your card become emergency contacts. Your height and weight are read from Health Connect; what comes from Health Connect wins over the card. Blood type, allergies and medications in Android's emergency information can't be read by other apps: copy them by hand.": [
    "Le nom, le téléphone, l'e-mail, l'anniversaire, l'adresse et la photo sont copiés depuis votre fiche, et les proches de votre fiche deviennent des contacts d'urgence. Votre taille et votre poids sont lus dans Health Connect ; ce qui vient de Health Connect l'emporte sur la fiche. Le groupe sanguin, les allergies et les médicaments des informations d'urgence d'Android ne peuvent pas être lus par d'autres apps : copiez-les à la main.",
    "Name, Telefon, E-Mail, Geburtstag, Adresse und Foto werden aus Ihrer Karte übernommen, und die Angehörigen auf Ihrer Karte werden Notfallkontakte. Größe und Gewicht werden aus Health Connect gelesen; was aus Health Connect kommt, hat Vorrang vor der Karte. Blutgruppe, Allergien und Medikamente aus den Notfallinformationen von Android können andere Apps nicht lesen: Übertragen Sie sie von Hand.",
    "Nome, telefono, e-mail, compleanno, indirizzo e foto vengono copiati dalla tua scheda, e i familiari della scheda diventano contatti di emergenza. Altezza e peso vengono letti da Health Connect; ciò che arriva da Health Connect prevale sulla scheda. Gruppo sanguigno, allergie e farmaci delle informazioni di emergenza di Android non possono essere letti da altre app: copiali a mano.",
    "Nome, telefone, e-mail, aniversário, endereço e foto são copiados do seu cartão, e os familiares do cartão viram contatos de emergência. Sua altura e seu peso são lidos do Health Connect; o que vem do Health Connect prevalece sobre o cartão. Tipo sanguíneo, alergias e medicamentos das informações de emergência do Android não podem ser lidos por outros apps: copie-os à mão.",
    "Имя, телефон, e-mail, день рождения, адрес и фото копируются из вашей карточки, а родственники из карточки становятся экстренными контактами. Рост и вес считываются из Health Connect; данные Health Connect важнее карточки. Группу крови, аллергии и лекарства из экстренной информации Android другие приложения прочитать не могут: перепишите их вручную."],
"Clear": ["Effacer", "Löschen", "Cancella", "Limpar", "Очистить"],
"To search your contacts, allow access to Contacts.": ["Pour chercher dans vos contacts, autorisez l'accès à Contacts.", "Um Ihre Kontakte zu durchsuchen, erlauben Sie den Zugriff auf Kontakte.",
    "Per cercare nei tuoi contatti, consenti l'accesso a Contatti.", "Para buscar nos seus contatos, permita o acesso a Contatos.", "Чтобы искать в контактах, разрешите доступ к Контактам."],
"Open app settings": ["Ouvrir les réglages de l'app", "App-Einstellungen öffnen", "Apri impostazioni dell'app", "Abrir ajustes do app", "Открыть настройки приложения"],
"Ask again": ["Redemander", "Erneut fragen", "Chiedi di nuovo", "Perguntar de novo", "Спросить снова"],
"There are no contacts on this phone.": ["Il n'y a aucun contact sur ce téléphone.", "Auf diesem Telefon gibt es keine Kontakte.", "Non ci sono contatti su questo telefono.",
    "Não há contatos neste telefone.", "На этом телефоне нет контактов."],
"No contact matches “{0}”.": ["Aucun contact ne correspond à « {0} ».", "Kein Kontakt passt zu „{0}“.", "Nessun contatto corrisponde a «{0}».", "Nenhum contato corresponde a “{0}”.", "Нет контактов по запросу «{0}»."],
"Tap to tick as many as you want.": ["Touchez pour en cocher autant que vous voulez.", "Tippen Sie, um beliebig viele zu markieren.", "Tocca per selezionarne quanti vuoi.",
    "Toque para marcar quantos quiser.", "Нажимайте, чтобы отметить сколько угодно."],
"Tap a contact to choose it.": ["Touchez un contact pour le choisir.", "Tippen Sie auf einen Kontakt, um ihn auszuwählen.", "Tocca un contatto per sceglierlo.",
    "Toque em um contato para escolhê-lo.", "Нажмите на контакт, чтобы выбрать его."],
"I couldn't read the card. Check that the app has Contacts permission.": ["Je n'ai pas pu lire la fiche. Vérifiez que l'app a l'autorisation Contacts.",
    "Die Karte konnte nicht gelesen werden. Prüfen Sie, ob die App Zugriff auf Kontakte hat.", "Non sono riuscito a leggere la scheda. Controlla che l'app abbia il permesso Contatti.",
    "Não consegui ler o cartão. Verifique se o app tem permissão de Contatos.", "Не удалось прочитать карточку. Проверьте, что у приложения есть доступ к Контактам."],
"Mother": ["Mère", "Mutter", "Madre", "Mãe", "Мать"],
"Father": ["Père", "Vater", "Padre", "Pai", "Отец"],
"Spouse": ["Conjoint(e)", "Ehepartner", "Coniuge", "Cônjuge", "Супруг(а)"],
"Partner": ["Partenaire", "Partner", "Partner", "Parceiro(a)", "Партнёр"],
"Child": ["Enfant", "Kind", "Figlio/a", "Filho(a)", "Ребёнок"],
"Brother": ["Frère", "Bruder", "Fratello", "Irmão", "Брат"],
"Sister": ["Sœur", "Schwester", "Sorella", "Irmã", "Сестра"],
"Parent": ["Parent", "Elternteil", "Genitore", "Pai/mãe", "Родитель"],
"Friend": ["Ami(e)", "Freund(in)", "Amico/a", "Amigo(a)", "Друг"],
"Relative": ["Proche", "Verwandte(r)", "Familiare", "Familiar", "Родственник"],
"Assistant": ["Assistant(e)", "Assistent(in)", "Assistente", "Assistente", "Помощник"],
"Manager": ["Responsable", "Vorgesetzte(r)", "Responsabile", "Chefe", "Руководитель"],
"Referred by": ["Recommandé par", "Empfohlen von", "Segnalato da", "Indicado por", "По рекомендации"],
"Health Connect isn't available on this phone.": ["Health Connect n'est pas disponible sur ce téléphone.", "Health Connect ist auf diesem Telefon nicht verfügbar.",
    "Health Connect non è disponibile su questo telefono.", "O Health Connect não está disponível neste telefone.", "Health Connect недоступен на этом телефоне."],
"The app doesn't have permission to read Health Connect. You can allow it in Settings › Security & privacy › Privacy › Health Connect.": [
    "L'app n'a pas l'autorisation de lire Health Connect. Vous pouvez l'autoriser dans Paramètres › Sécurité et confidentialité › Confidentialité › Health Connect.",
    "Die App darf Health Connect nicht lesen. Sie können es unter Einstellungen › Sicherheit und Datenschutz › Datenschutz › Health Connect erlauben.",
    "L'app non ha il permesso di leggere Health Connect. Puoi consentirlo in Impostazioni › Sicurezza e privacy › Privacy › Health Connect.",
    "O app não tem permissão para ler o Health Connect. Você pode permitir em Configurações › Segurança e privacidade › Privacidade › Health Connect.",
    "У приложения нет доступа к Health Connect. Разрешите его в Настройки › Безопасность и конфиденциальность › Конфиденциальность › Health Connect."],
"Health Connect has no height or weight for you. Health apps (Fit, Samsung Health, your scale…) save them there if you allow it.": [
    "Health Connect n'a ni votre taille ni votre poids. Les apps de santé (Fit, Samsung Health, votre balance…) les y enregistrent si vous l'autorisez.",
    "Health Connect hat weder Ihre Größe noch Ihr Gewicht. Gesundheits-Apps (Fit, Samsung Health, Ihre Waage…) speichern sie dort, wenn Sie es erlauben.",
    "Health Connect non ha altezza né peso. Le app di salute (Fit, Samsung Health, la tua bilancia…) li salvano lì se lo consenti.",
    "O Health Connect não tem sua altura nem seu peso. Apps de saúde (Fit, Samsung Health, sua balança…) salvam esses dados lá se você permitir.",
    "В Health Connect нет вашего роста и веса. Приложения для здоровья (Fit, Samsung Health, ваши весы…) сохраняют их туда, если вы разрешите."],
}
PERFIL.update(_hc("Travels2World"))
PERFIL.update(_hc("TravelsERD"))

# Completar automáticamente al abrir "Mis datos"
PERFIL.update({
"Fill in automatically": ["Remplir automatiquement", "Automatisch ausfüllen", "Compila automaticamente", "Preencher automaticamente", "Заполнять автоматически"],
"You can change or delete anything. This happens on its own each time you open My info; turn it off in Personal details.": [
    "Vous pouvez tout modifier ou supprimer. Cela se fait tout seul chaque fois que vous ouvrez Mes infos ; désactivez-le dans Données personnelles.",
    "Sie können alles ändern oder löschen. Das passiert jedes Mal von selbst, wenn Sie „Meine Daten“ öffnen; ausschalten unter Persönliche Daten.",
    "Puoi modificare o eliminare qualsiasi cosa. Succede da solo ogni volta che apri I miei dati; si disattiva in Dati personali.",
    "Você pode alterar ou apagar o que quiser. Isso acontece sozinho sempre que você abre Meus dados; desative em Dados pessoais.",
    "Всё можно изменить или удалить. Это происходит само при каждом открытии «Моих данных»; отключается в «Личных данных»."],
"When you open My info, Health and your card are read again, and your relatives (Mom, Dad, your partner…) are added as emergency contacts. If you delete one, it doesn't come back.": [
    "À l'ouverture de Mes infos, Santé et votre fiche sont relues, et vos proches (Maman, Papa, votre partenaire…) sont ajoutés comme contacts d'urgence. Si vous en supprimez un, il ne revient pas.",
    "Beim Öffnen von „Meine Daten“ werden Health und Ihre Karte erneut gelesen, und Ihre Angehörigen (Mama, Papa, Ihr Partner…) werden als Notfallkontakte hinzugefügt. Gelöschte kommen nicht zurück.",
    "Aprendo I miei dati, Salute e la tua scheda vengono rilette e i tuoi familiari (Mamma, Papà, il tuo partner…) vengono aggiunti come contatti di emergenza. Se ne elimini uno, non torna.",
    "Ao abrir Meus dados, o Saúde e seu cartão são lidos de novo, e seus familiares (Mãe, Pai, seu parceiro…) são adicionados como contatos de emergência. Se você apagar um, ele não volta.",
    "При открытии «Моих данных» «Здоровье» и ваша карточка читаются заново, а родственники (Мама, Папа, партнёр…) добавляются в экстренные контакты. Удалённые не возвращаются."],
"When you open My info, your card and Health Connect are read again, and your relatives (Mom, Dad, your partner…) and favorites are added as emergency contacts. If you delete one, it doesn't come back.": [
    "À l'ouverture de Mes infos, votre fiche et Health Connect sont relus, et vos proches (Maman, Papa, votre partenaire…) et favoris sont ajoutés comme contacts d'urgence. Si vous en supprimez un, il ne revient pas.",
    "Beim Öffnen von „Meine Daten“ werden Ihre Karte und Health Connect erneut gelesen, und Ihre Angehörigen (Mama, Papa, Ihr Partner…) und Favoriten werden als Notfallkontakte hinzugefügt. Gelöschte kommen nicht zurück.",
    "Aprendo I miei dati, la tua scheda e Health Connect vengono riletti e i tuoi familiari (Mamma, Papà, il tuo partner…) e preferiti vengono aggiunti come contatti di emergenza. Se ne elimini uno, non torna.",
    "Ao abrir Meus dados, seu cartão e o Health Connect são lidos de novo, e seus familiares (Mãe, Pai, seu parceiro…) e favoritos são adicionados como contatos de emergência. Se você apagar um, ele não volta.",
    "При открытии «Моих данных» ваша карточка и Health Connect читаются заново, а родственники (Мама, Папа, партнёр…) и избранные добавляются в экстренные контакты. Удалённые не возвращаются."],
})
