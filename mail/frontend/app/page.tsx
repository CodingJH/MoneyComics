import { Suspense } from "react";
import MailApp from "@/components/MailApp";

export default function Page() {
  return <Suspense><MailApp /></Suspense>;
}
