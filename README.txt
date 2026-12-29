PREZENTY - plugin swiateczny (Paper 1.21.4+, Java 21)

JAK ZROBIC PLIK .jar
A) Przez GitHub (bez instalowania czegokolwiek):
   1. Zaloz nowe repozytorium i wrzuc CALA zawartosc folderu Prezenty (razem z folderem .github).
   2. Zakladka Actions -> "Budowanie pluginu" -> poczekaj na zielony znaczek.
   3. Na dole strony pobierz "Prezenty-jar" i wypakuj.
B) Na komputerze z Java 21 i Maven: w folderze Prezenty wpisz  mvn package
   Gotowy plik: target/Prezenty-1.0.jar

INSTALACJA: wrzuc jar do folderu plugins i zrestartuj serwer.

KOMENDY (operator / prezenty.admin)
/prezent                              menu i edycja dropu
/prezent daj <gracz|*> <1-3> [ilosc]  rozdawanie (dziala tez z konsoli i komendblokow - do eventu)

Drop zapisuje sie w plugins/Prezenty/drop.yml
