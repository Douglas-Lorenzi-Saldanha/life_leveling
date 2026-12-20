# Regras do R8 (encolhe e otimiza o APK de release).

# Mantém os nomes legíveis: o relatório de travamento continua dizendo
# exatamente o arquivo e a linha do erro.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable,*Annotation*,InnerClasses,Signature,EnclosingMethod

# Dados salvos em JSON (kotlinx.serialization): mantidos inteiros por segurança,
# para nunca perder o progresso salvo por causa da otimização.
-keep class com.lorenziinfo.lifeleveling.data.** { *; }
-keepclassmembers class com.lorenziinfo.lifeleveling.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
