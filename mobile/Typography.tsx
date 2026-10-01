import React from "react";
import {StyleSheet,Text as RNText,TextInput as RNTextInput} from "react-native";

const fonts={
  "400":"GoogleSansFlex_400Regular",
  "500":"GoogleSansFlex_500Medium",
  "600":"GoogleSansFlex_600SemiBold",
  "700":"GoogleSansFlex_700Bold",
  "800":"GoogleSansFlex_800ExtraBold",
  "900":"GoogleSansFlex_900Black"
} as const;

function fontFor(style:any){
  const flat=StyleSheet.flatten(style)||{};
  if(flat.fontFamily)return flat.fontFamily;
  return fonts[String(flat.fontWeight||"400") as keyof typeof fonts]||fonts["400"];
}

export function Text(props:React.ComponentProps<typeof RNText>){
  return <RNText {...props} style={[{fontFamily:fontFor(props.style)},props.style]}/>;
}

export function TextInput(props:React.ComponentProps<typeof RNTextInput>){
  return <RNTextInput {...props} style={[{fontFamily:fontFor(props.style)},props.style]}/>;
}
