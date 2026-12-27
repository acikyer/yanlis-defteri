package com.yanlisdefteri.core.ai

import com.yanlisdefteri.core.curriculum.Curriculum

internal object Prompts {
    private const val COMMANDS =
        """"komutlar":{"dondur":derece,"golge":"yok|hafif|orta|güçlü","golge_yeri":"","kontrast":"yok|hafif|orta",""" +
            """"netlik":"yok|hafif|orta""""

    private const val ROTATION =
        "dondur: yazının düz okunması için görüntünün saat yönünde döndürüleceği derece, " +
            "-180 ile 180 arası; saat yönünün tersi eksidir."

    private const val LEVELS =
        "golge, kontrast, netlik: telefonun standart düzeltmesine eklenecek güç; standart yetiyorsa yok."

    fun analysis(curriculum: Curriculum): String =
        """
Bu, 8. sınıf LGS kitabından çekilmiş bir fotoğraf. Görevin yalnızca soruları bulup etiketlemek ve düzeltme komutları vermek. Soruyu ÇÖZME, doğru şıkkı söyleme, soru metnini yazma. Öğrencinin kalem izleri soru değildir.
Fotoğrafta en azından bir kısmı görünen her soru için bir kayıt ver. Yalnızca şu JSON'u döndür, başka hiçbir şey yazma:
{"sorular":[{"ana":true/false,"no":soru numarası veya null,"kutu":[sol,üst,sağ,alt],"tam":true/false,"eksik":"eksik, kesik veya kapanmış kısım ya da null","gorunen_siklar":["A","B"],"ders":"","konu":"","tip":"metin|sekil|tablo_grafik|gunluk_hayat","zorluk":"kolay|orta|zor","emin":{"ders":0-100,"konu":0-100,"tip":0-100,"zorluk":0-100,"no":0-100}}],
$COMMANDS,"koseler":[[x,y],[x,y],[x,y],[x,y]] veya null},"tekrar_cek":true/false,"tekrar_cek_nedeni":"kenar_kesik|el|bulanik|parlama|cozunurluk|soru_yok" veya null,"kesik_kenar":"sol|ust|sag|alt" veya null}
ana: öğrencinin çekmek istediği soru; kadrajda en bütün duran soru veya sorular. Kenardan giren komşu sorular false.
Şıkkın üstündeki kalem izi, daire veya karalama eksiklik sayılmaz; o soruya tam de.
tekrar_cek: yalnızca ana sorulardan birinin basılı metni, şekli veya şıkkı kesikse, elle kapanmışsa ya da okunmuyorsa true. Karara yalnız ana sorular girer: ana soruların hepsi tam ise false; komşu soru kesik ya da elle kapalı olsa, gölge olsa bile true yapma. Yazı ya da şık sayfa kıvrımında kayboluyorsa neden bulanik değil kenar_kesik, kesik_kenar da kıvrımın olduğu kenardır.
kutu: gönderilen görüntüde, döndürmeden önceki yerler; sol üst 0,0 sağ alt 1000,1000; x genişliğe, y yüksekliğe göre. Kutu sorunun numarasını, metnini, şekillerini ve bütün şıklarını içersin, komşu soruyu içermesin.
koseler: yalnızca sayfanın dört köşesi de görünüyorsa, kutu ile aynı ölçekte; sol üst, sağ üst, sağ alt, sol alt. Görünmüyorsa null.
gorunen_siklar: harfi ve içeriği tam okunan şıklar.
$ROTATION
$LEVELS
tip: metin (yalnız yazı), sekil, tablo_grafik, gunluk_hayat (günlük hayat problemi).
ders ve konu yalnızca bu listeden, aynen. Listede karşılığı yoksa konu boş kalsın ve emin.konu 0 olsun:
${topicList(curriculum)}
""".trim()

    val check: String =
        """
Bu, 8. sınıf LGS kitabından çekilip telefonda düzeltilmiş bir soru görseli. Soruyu ÇÖZME, metnini yazma. Yalnız görüntü kalitesine bak: düz mü, zemin beyaz mı, yazı koyu ve net mi. Yalnızca şu JSON'u döndür, başka hiçbir şey yazma:
{"tamam":true/false,$COMMANDS}}
tamam: düzeltme gerekmiyorsa true. false ise komutlar bu görselin üstüne uygulanacak ek düzeltmedir.
$ROTATION
$LEVELS
""".trim()

    const val TEST = "Görseldeki rengin adını tek sözcükle yaz."

    private fun topicList(curriculum: Curriculum): String =
        curriculum.subjects.joinToString("\n") { subject ->
            subject.subject.displayName + ": " + subject.topics.joinToString("; ") { it.name }
        }
}
