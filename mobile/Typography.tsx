import React from "react";
import {StyleSheet,Text as RNText,TextInput as RNTextInput} from "react-native";

const GOOGLE_SANS_FLEX = {
  "400":"GoogleSansFlex_400Regular",
  "500":"GoogleSansFlex_500Medium",
  "600":"GoogleSansFlex_600SemiBold",
  "700":"GoogleSansFlex_700Bold",
  "800":"GoogleSansFlex_800ExtraBold",
  "900":"GoogleSansFlex_900Black"
} as const;

function fontFor(style:any){
  const flat=StyleSheet.flatten(style)||{};
  return GOOGLE_SANS_FLEX[String(flat.fontWeight||"400") as keyof typeof GOOGLE_SANS_FLEX]||GOOGLE_SANS_FLEX["400"];
}

/**
 * Global e-Pay typography.
 *
 * Google Sans Flex is the application's primary/enforced typeface.
 * Individual screens may change size, weight, colour, spacing, etc.,
 * but they should not replace the font family.
 */
export function Text(props:React.ComponentProps<typeof RNText>){
  return <RNText {...props} style={[{fontFamily:fontFor(props.style)},props.style,{fontFamily:fontFor(props.style)}]}/>;
}

export function TextInput(props:React.ComponentProps<typeof RNTextInput>){
  return <RNTextInput {...props} style={[{fontFamily:fontFor(props.style)},props.style,{fontFamily:fontFor(props.style)}]}/>;
}
