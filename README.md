# XYZ Client (Minecraft 1.21.4, Fabric)

Tylko auto rynek. Kod napisany od zera.

## Jak zrobić z tego plik .jar

**Na swoim komputerze** (potrzebne: JDK 21, Gradle 8.14, internet):

    gradle build

Gotowy mod: `build/libs/xyz-client-1.0.0.jar` (nie ten z dopiskiem `-sources`).

**Bez instalowania czegokolwiek:** wrzuć zawartość tego folderu (razem z ukrytym
folderem `.github`) do swojego repozytorium na GitHubie. W zakładce *Actions*
zbuduje się plik `xyz-client` do pobrania.

Do `mods` potrzebny jest też **Fabric API** dla 1.21.4. Nie wrzucaj jednocześnie
starego klienta.

## Używanie

* Prawy Shift - menu, Y - start/stop (działa też przy otwartym rynku).
* OFERTY: przedmiot, maksymalna cena za sztukę, opcjonalnie cena sprzedaży za sztukę.
  `minecraft:diamond` pasuje tylko do diamentu, `diament` - do każdej nazwy z tym słowem.
  Ceny można wpisywać jako `10k`, `2,5m`.
* Domyślnie włączony jest **tryb testowy**: bot tylko pisze, co by kupił.

## Pierwsze uruchomienie na serwerze

1. Otwórz rynek ręcznie. Sprawdź tytuł okna i jak wygląda linia z ceną w opisie przedmiotu.
2. W zakładce RYNEK popraw komendę, regex tytułu i regex ceny (liczba musi być w nawiasach).
3. Sloty liczy się od 0, od lewego górnego rogu, rzędami po 9.
   Slot odświeżania -1 = zamknij i otwórz rynek ponownie. Slot potwierdzenia -1 = brak okna.
4. Sprawdź w trybie testowym, czy bot wskazuje dobre oferty i dobre ceny.
5. Dopiero potem wyłącz tryb testowy, najlepiej z małym budżetem.

## Ograniczenia

* Auto sprzedaż działa tylko dla rzeczy kupionych w bieżącej sesji, które trafiły na pasek.
  Jeśli serwer wysyła zakupy do magazynu, bot ich nie wystawi.
* Wiele serwerów zabrania botów na rynku i za to banuje. Sprawdź regulamin.
* Ustawienia: `config/xyz-client.json`.
