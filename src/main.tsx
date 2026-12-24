import { createRoot } from "react-dom/client";
import "@fontsource-variable/inter/wght.css";
import "@fontsource-variable/geist/wght.css";
import "@/components/curve/foundation.css";
import "./app.css";
import { App } from "./app";

createRoot(document.getElementById("root")!).render(<App />);
